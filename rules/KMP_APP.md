# KMP-приложение на `commons`

Правила для KMP-приложений на `app-model` + `app-projector` (пример — `PinFin`).
В остальных проектах не применяются.

Общие правила — в `KOTLIN.md`; специфика `commons` — там же, раздел «Использование `commons`». Правила разработки самого `commons` — в `../AGENTS.md`.

---

## Связка Skeleton / Model / Projector

Три слоя с разной ответственностью:

- **Skeleton** — сериализуемый снимок состояния.
- **Model** — состояние и бизнес-логика.
- **Projector** — Compose-представление.

### Skeleton

`Skeleton` — `@Serializable data class`, в котором лежит только состояние, необходимое для восстановления экрана.

Обычно `Skeleton` объявляется вложенным в `Model` (`AmountModel.Skeleton`). В примере ниже он показан отдельно, чтобы было видно содержимое.

```kotlin
@file:UseSerializers(MutableStateFlowSerializer::class)

@Serializable
data class Skeleton(
    val amount: MutableStateFlow<String> = "".toMutableStateFlowAsInitial(),
    val comment: CommentModel.Skeleton,
) {

    companion object {

        fun createForNew(): Skeleton = Skeleton(
            comment = CommentModel.Skeleton.createForNew(),
        )

        fun createForEdit(comment: Comment): Skeleton = Skeleton(
            comment = CommentModel.Skeleton.createForEdit(comment),
        )
    }
}
```

Правила:

- в `Skeleton` нет бизнес-логики и Compose;
- реактивное состояние — `MutableStateFlow`;
- `MutableStateFlow` сериализуется через `MutableStateFlowSerializer`;
- дочерние состояния — вложенные `Skeleton`;
- `createForNew` / `createForEdit` — фабрики для сценариев создания;
- производные значения в `Skeleton` не хранятся — они вычисляются в `Model`.

### Сериализаторы скелетона

Если в `Skeleton` используется специальный тип, его сериализатор **обязательно** указывается в `@file:UseSerializers`:

| Тип | Сериализатор |
|---|---|
| `MutableStateFlow` | `MutableStateFlowSerializer` |
| `NonEmptyList` | `NonEmptyListSerializer` |
| `Option` | `OptionSerializer` |
| `Either` | `EitherSerializer` |

```kotlin
@file:UseSerializers(
    MutableStateFlowSerializer::class,
    NonEmptyListSerializer::class,
    OptionSerializer::class,
    EitherSerializer::class,
)
```

Правила:

- указываются только те сериализаторы, чьи типы реально есть в файле;
- не полагаться на глобальные сериализаторы;
- файл со `Skeleton` должен быть самодостаточным по сериализации.

### Model

`Model` владеет состоянием и поведением. В конструктор получает `scope`, `Dependencies` и `Skeleton`.

```kotlin
class AmountModel(
    private val scope: CoroutineScope,
    private val dependencies: Dependencies,
    private val skeleton: Skeleton,
) {

    @Pipe(fromArguments = true)
    interface Dependencies {
        val formatter: AmountFormatter

        fun child(): ChildModel.Dependencies

        companion object
    }

    val value: StateFlow<String> = skeleton.amount

    val formatted: StateFlow<String> = skeleton.amount
        .mapState(scope) { raw ->
            dependencies.formatter.format(raw)
        }

    fun setValue(raw: String) {
        skeleton.amount.value = raw
    }
}
```

Правила:

- `Model` не импортирует Compose;
- `Model` не создаёт `CoroutineScope`;
- состояние читается из `Skeleton`, производные значения — через `mapState`/`mapWithScope`/`derivedStateFlowOf`;
- побочные эффекты — через `scope` и явные зависимости;
- дочерние модели создаются из `dependencies.child()` и получают свой `Skeleton`.

### Projector

`Projector` превращает состояние `Model` в Compose-дерево. В конструктор получает `Model` и свои `Dependencies`.

```kotlin
class AmountProjector(
    private val model: AmountModel,
    private val dependencies: Dependencies,
) {

    @Pipe(fromArguments = true)
    interface Dependencies {
        val localization: Localization

        fun child(): ChildProjector.Dependencies

        companion object
    }

    @Composable
    fun Content(
        modifier: Modifier = Modifier,
    ) {
        val value by model.value.collectAsState()

        STextField(
            modifier = modifier,
            value = value,
            placeholder = dependencies.localization.amount,
            onValueChange = model::setValue,
        )
    }
}
```

Правила:

- `Projector` не содержит бизнес-логики;
- состояние только читается из `Model`;
- действия вызывают методы `Model`;
- дочерние проекторы создаются из `dependencies.child()`;
- Compose-зависимости (локализация, тема, навигация) — в `Projector.Dependencies`.

### Dependencies

`Dependencies` есть и у `Model`, и у `Projector`:

- `val` — зависимости, нужные текущему уровню;
- `fun` — зависимости вложенных уровней;
- `@Pipe` и режимы `fromArguments`/`fromInputs` описаны в `KOTLIN.md`, раздел `@Pipe`;
- если `Dependencies.impl(...)` вызывается напрямую, интерфейсу нужен `@Pipe(fromArguments = true)` и `companion object`;
- `impl` вызывается только в composition root;
- `CoroutineScope` и `Skeleton` передаются в конструктор, а не через `Dependencies`.

```kotlin
val model = AmountModel(
    scope = scope,
    dependencies = AmountModel.Dependencies.impl(
        formatter = formatter,
    ),
    skeleton = skeleton.amount,
)

val projector = AmountProjector(
    model = model,
    dependencies = AmountProjector.Dependencies.impl(
        localization = localization,
    ),
)
```

### Связывание

1. Root создаёт `RootModel.Dependencies.impl(...)` и `RootProjector.Dependencies.impl(...)`.
2. `RootModel` создаёт дочерние модели, передавая им `Skeleton` и `Dependencies`.
3. `RootProjector` создаёт дочерние проекторы, передавая им `Model` и `Dependencies`.
4. `Skeleton` восстанавливается фабрикой `RootModelFactory`.
5. `Projector` пересоздаётся из `Model`, когда это нужно Compose.

`Part`/`enum` для частей экрана — **исключение**, а не правило. Он нужен только если экран действительно состоит из нескольких независимых частей с общей навигацией.

## Чек-лист

1. `XxxModel` и `XxxProjector` парные, имена совпадают.
2. `Skeleton` — `@Serializable data class`, без бизнес-логики.
3. `MutableStateFlow` в скелете сериализуется через `MutableStateFlowSerializer`.
4. Для `NonEmptyList`/`Option`/`Either` в скелетоне указаны `NonEmptyListSerializer`/`OptionSerializer`/`EitherSerializer`.
5. Для скелета есть `createForNew` и `createForEdit`, если оба сценария актуальны.
6. `Model` не импортирует Compose, `Projector` не содержит бизнес-логики.
7. `Dependencies` — вложенный `@Pipe interface`: `val` для текущего уровня, `fun` для вложенных.
8. `Dependencies.impl` вызывается только в composition root.
9. `CoroutineScope` передаётся явно; `GlobalScope` не используется.
10. `Part` используется только при реальной многопанельной навигации.