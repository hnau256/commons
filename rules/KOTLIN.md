# Правила написания Kotlin-кода

Документ для людей и агентов. Применим к любому Kotlin-коду.

Если проект использует `commons`, действует раздел «Использование `commons`».

Примеры помечены словами **Плохо** и **Хорошо**.

---

# Git: только после апрува

Это правило для агентов, а не для Kotlin-кода. Оно действует во всех проектах, где применяется этот документ.

Агент читает git свободно: `status`, `diff`, `log`, `show`, `blame`.

Любая операция, которая меняет индекс, историю или удалённый репозиторий, выполняется только после явного апрува пользователя. Это включает:

- `git add`, `git commit`, `git push`;
- `git tag`, `git branch`, `git checkout`, `git switch`;
- `git merge`, `git rebase`, `git cherry-pick`;
- `git reset`, `git restore`, `git stash`, `git clean`;
- `git rm`, `git mv`.

Апрув действует на одну конкретную операцию или партию изменений. Он не переносится на следующие изменения и не подразумевается просьбой «внеси изменения» или «поправь код».

Перед коммитом агент показывает сводку изменений и ждёт отдельного «коммить». Если коммит уже был сделан без апрува — агент сообщает об этом и не пушит; исправление выполняется только по указанию пользователя.

---

# Дух правил

Правила — не чек-лист, а способ думать о коде.

Хороший код:

- моделирует домен типами, а не комментариями;
- читается как объяснение;
- использует самый точный смысловой API;
- не добавляет церемонию и защитный код;
- выглядит как окружающий код.

Если правило мешает выразить смысл — пересмотри модель. Если модель верная, а правило конфликтует — обсуди правило.

---

# Жёсткие ограничения

Это не стилистические предпочтения, а запреты.

- Без комментариев, KDoc и `TODO`. Исключение — короткое «почему» для неочевидного внешнего ограничения.
- Без позиционной деструктуризации.
- Без `!!`, `is`, `as`, `as?`, `castOrNull`, `castOrElse`, `castOrThrow`.
- Без `when` по своим `sealed`/`enum`, для которых используется `@Fold`.
- `if` — только для управления потоком. Тело `if`/`else` всегда в фигурных скобках.
- Ожидаемая невалидность не выражается исключением.
- Устаревший API — только `@Deprecated(level = DeprecationLevel.ERROR)`.

---

# Типы и состояние

- Инварианты выражаются типами, а не документацией.
- Невозможные состояния не должны быть выразимы.
- У данных один источник истины: копия создаёт два места, которые могут разойтись.
- Поле, имеющее смысл только в одном варианте, живёт в этом варианте.
- Если данные можно вычислить из других, они не хранятся: вычисляй их.
- Если все варианты `sealed` хранят одно и то же поле, оно выносится во внешний `data class`, а `sealed` описывает только различие.
- Идентификатор, заголовок, порядок и роль — свойства контекста, а не объекта.
- Объект валиден сразу после создания, без двухфазной инициализации.
- API не должно позволять использовать себя неправильно.
- Защитный код для ограничений, уже гарантированных типами, запрещён.

**Плохо:**
```kotlin
data class Request(
    val isLoading: Boolean,
    val value: String?,
    val error: Throwable?,
)
```

**Хорошо:**
```kotlin
sealed interface Request {
    data object Loading : Request
    data class Ready(val value: String) : Request
    data class Failed(val error: Throwable) : Request
}
```

**Плохо:**
```kotlin
data class PaymentMethod(
    val isCard: Boolean,
    val cardNumber: String?,
    val iban: String?,
)
```

Здесь `isCard = true` не запрещает `iban`, а `isCard = false` не запрещает `cardNumber`. Валидны только два состояния из четырёх.

**Хорошо:**
```kotlin
sealed interface PaymentMethod {
    data class Card(val number: CardNumber) : PaymentMethod
    data class BankAccount(val iban: Iban) : PaymentMethod
}
```

**Плохо:**
```kotlin
sealed interface Page<T> {
    data class Last<T>(val items: List<T>) : Page<T>
    data class More<T>(val items: List<T>, val nextCursor: Cursor) : Page<T>
}
```

**Хорошо:**
```kotlin
data class Page<T>(
    val items: List<T>,
    val continuation: PageContinuation,
)

sealed interface PageContinuation {
    data object Last : PageContinuation
    data class More(val nextCursor: Cursor) : PageContinuation
}
```

**Плохо:**
```kotlin
data class User(
    val id: UserId,
    val name: String,
)

interface UserRepository {
    operator fun get(userId: UserId): User
}
```

`userId` уже задаёт, какого пользователя мы получили, поэтому `id` внутри `User` — лишняя копия. Если идентификатор нужен рядом с объектом, используй `KeyValue<UserId, User>`.

**Хорошо:**
```kotlin
data class User(
    val name: String,
)

interface UserRepository {
    operator fun get(userId: UserId): User
}
```

**Плохо:**
```kotlin
data class Account(
    val amount: Int,
    val isEmpty: Boolean,
)
```

`isEmpty` всегда определяется через `amount`. Хранение копии позволяет им разойтись.

**Хорошо:**
```kotlin
data class Account(
    val amount: Int,
) {
    val isEmpty: Boolean
        get() = amount == 0
}
```

- Варианты без данных — `data object`.
- Пустота невозможна по домену → `NonEmptyList`/`NonEmptySet`.
- Бизнес-логика — чистые функции и композиция.
- Время, ID и IO передаются как зависимости.

**Плохо:**
```kotlin
fun isExpired(token: Token): Boolean =
    token.expiresAt < Clock.System.now()
```

**Хорошо:**
```kotlin
fun isExpired(token: Token, now: Instant): Boolean =
    token.expiresAt < now
```

**Плохо:**
```kotlin
data class Group(
    val members: List<User>,
)
```

**Хорошо:**
```kotlin
data class Group(
    val members: NonEmptyList<User>,
)
```

## Мутабельность

По умолчанию — `val`, `data class`, `copy` и снимки. Изменение — это переход `Snapshot -> Snapshot`, а не набор независимых правок отдельных полей.

- `var` допустим только локально или внутри изолированной mutable-обёртки.
- Публичные коллекции неизменяемы снаружи; mutable-коллекции и `var` не утекают наружу.
- Если без мутации не обойтись, изолируй её:
  - один владелец состояния;
  - одна mutable-обёртка (`StateFlow`, `Mutex`, actor, транзакция);
  - снаружи — только immutable-снимок или `StateFlow`.
- Переход атомарен: читатель видит либо старое состояние, либо новое, но никогда — половину.
- Не держи несколько `var`, которые обязаны меняться вместе. Собери их в один `data class`/`sealed`-снимок и заменяй целиком.
- Инварианты проверяются на границе перехода, а не размазаны по сеттерам.
- Если состояние лежит в БД, переход оформляется одной транзакцией.

**Плохо:**
```kotlin
class Elevator {
    var floor: Int = 1
    var doorsOpen: Boolean = false

    fun moveTo(targetFloor: Int) {
        doorsOpen = false
        floor = targetFloor
    }
}
```

Два `var` обязаны меняться вместе, но читатель может увидеть новый `floor` при ещё открытых дверях.

**Хорошо:**
```kotlin
data class ElevatorState(
    val floor: Int,
    val doorsOpen: Boolean,
)

class Elevator {
    private val mutableState = MutableStateFlow(
        ElevatorState(
            floor = 1,
            doorsOpen = false,
        )
    )

    val state: StateFlow<ElevatorState> = mutableState.asStateFlow()

    fun update(
        block: (ElevatorState) -> ElevatorState,
    ) {
        mutableState.update(block)
    }
}
```

Снаружи — только `StateFlow` со снимком, внутри — одна mutable-обёртка, а `update` заменяет снимок целиком. Если состояние не потоковое, ту же роль играют `Mutex`, actor или транзакция.

## Конструкторы и превратники

- Конструктор не возвращает значение и не может сообщить об ошибке. Валидация — в фабричной функции `create(raw): Either<Error, T>`.
- Total-функция, возвращающая обычный `T`, принимает только валидный вход и не парсит его.
- Функция, возвращающая `Either`/`Option`, может быть превратником: `either { val input = parse(raw).bind(); ... }`.
- Отдельный `parse` нужен, когда граница общая для нескольких функций или парсинг сложный.
- Не создавай превратник ради церемонии: если вход уже валиден по типу, он не нужен.

**Плохо:**
```kotlin
class User {
    var name: String? = null
    fun validate() = ...
}
```

**Хорошо:**
```kotlin
class User private constructor(val name: String) {
    companion object {
        fun create(name: String): Either<Error, User> = either {
            val normalized = name.trim()
            ensure(normalized.isNotEmpty()) { Error.EmptyName }
            User(normalized)
        }
    }
}
```

---

# Ветвление и отсутствие значения

- Выбор значения — по вариантам, а не по проверкам типов.
- `fold` — для исчерпывающего ветвления по своим `sealed`/`enum`.
- `fold` — не универсальная замена каждой операции. Если у операции есть точное имя (`getOrElse`, `onSome`, `ifNull`, `ifTrue`, `mapValues`) — используй его, а не `fold` с пустой веткой.
- В `fold` каждая ветка осмысленна; `null`/`Unit` только ради исчерпываемости — сигнал пересмотреть модель.
- Если на участке нужен только один вариант, туда, вероятно, должен приходить более узкий тип.
- `if` разрешён для управления потоком: ранний выход, циклы, `require`/`check`, Compose-присутствие.
- Для раннего выхода `if`/guard clause лучше, чем `fold*`: `fold*` выбирает значение, `if` управляет потоком.
- `when` по своим `sealed`/`enum` запрещён.
- `is`, `as`, `as?` запрещены.
- `castOrNull`/`castOrElse`/`castOrThrow` запрещены как замена ветвлению.
- Приведение типов — только на границе (парсинг/десериализация) через парсер или маппер, возвращающий `Either`.
- `when` должен быть исчерпывающим; `else` не закрывает будущие варианты.
- `when { ... }` допустим для 3+ взаимно исключающих условий и value-based диспетчеризации.

**Плохо:**
```kotlin
val color = if (selected) {
    activeColor
} else {
    inactiveColor
}
```

**Хорошо:**
```kotlin
val color = selected.foldBoolean(
    ifTrue = { activeColor },
    ifFalse = { inactiveColor },
)
```

**Плохо:**
```kotlin
val opposite = when (side) {
    Side.Start -> Side.End
    Side.Top -> Side.Bottom
    ...
}
```

**Хорошо:**
```kotlin
val opposite = side.fold(
    ifStart = { Side.End },
    ifTop = { Side.Bottom },
    ifEnd = { Side.Start },
    ifBottom = { Side.Top },
)
```

**Плохо:**
```kotlin
if (value is Foo) { ... }
val foo = value as Foo
val foo = value as? Foo
```

**Хорошо:**
```kotlin
sealed interface Event {
    data class Clicked(val x: Int) : Event
    data class Typed(val text: String) : Event
}

val description = event.fold(
    ifClicked = { clicked -> "click at ${clicked.x}" },
    ifTyped = { typed -> "text: ${typed.text}" },
)
```

Если ветка `fold` возвращает `null` или `Unit` только чтобы `fold` сошёлся, вероятно, модель выбрана неверно: на участок должен приходить более узкий тип либо поведение должно жить в самом `sealed`-типе.

## Nullable и отсутствие значения

- Nullable — для локальной необязательности. Если отсутствие значения часть домена — `Option`/`Either`/`Result`.
- `!!` запрещён.
- Не полагаться на smart cast: после проверки явно присваивай значение или используй `?: return`.
- `?:` — только тривиальный fallback: `return`, `throw`, `error(...)`, литерал или простая константа.
- `?.let` — только «преобразовать, если есть», без `else`.
- Для двух веток nullable — `foldNullable`; для null-ветки — `ifNull`; для `Boolean` — `foldBoolean`/`ifTrue`/`ifFalse`.
- `if (x == null) ... else ...` для выбора значения запрещён.

**Плохо:**
```kotlin
val result = value ?: run {
    log("missing")
    createDefault()
}
```

**Хорошо:**
```kotlin
val result = value.ifNull {
    log("missing")
    createDefault()
}
```

**Плохо:**
```kotlin
val title = if (user == null) {
    "anonymous"
} else {
    user.name
}
```

**Хорошо:**
```kotlin
val title = userOrNull.foldNullable(
    ifNull = { "anonymous" },
    ifNotNull = { user -> user.name },
)
```

**Хорошо:**
```kotlin
val index = items.indexOf(item).takeIf { it >= 0 } ?: return
val max = items.maxOfOrNull(Selector::value) ?: 0
val title = userOrNull?.let(User::displayName)
val titleWithDefault = userOrNull.map(User::displayName).getOrElse { "anonymous" }
```

---

# Ошибки и валидация

- Ожидаемые ошибки — в типе результата (`Result`, `Either`, `Option`), а не в исключениях.
- Невалидный ввод и внешние данные возвращаются как ошибка, а не через `require`/`check`.
- Исключения — только для программных ошибок и невозможных состояний.
- `require`/`check`/`error` допустимы только когда нарушение означает баг в коде, а не ожидаемую невалидность.
- Ошибка содержит контекст: что не так и где.
- Молчаливые деградации (`null`, пустое значение, «дефолт» при невалидных данных) запрещены.
- Валидация — на входе: **parse, don't validate**.
- Многошаговые проверки — через `Raise`/`bind`, а не цепочку `if`.
- Обязательная инфраструктура падает сразу и понятно.

**Плохо:**
```kotlin
fun parseAge(raw: String): Int? =
    raw.toIntOrNull()
```

**Хорошо:**
```kotlin
fun parseAge(raw: String): Either<Error, Age> = either {
    val value = raw
        .toIntOrNull()
        .toEither { Error("Age must be a number: $raw") }
        .bind()
    Age.create(value)
}
```

**Плохо:**
```kotlin
fun create(name: String): User {
    require(name.isNotBlank())
    return User(name)
}
```

**Хорошо:**
```kotlin
fun create(name: String): Either<Error, User> = either {
    ensure(name.isNotBlank()) { Error.EmptyName }
    User(name)
}
```

**Хорошо, только для программной ошибки:**
```kotlin
check(state != State.Closed) { "Invariant violated: write to closed state" }
```

## Raise-билдеры

- `either {}` / `Raise` — по умолчанию для ожидаемых ошибок.
- Свой raise-билдер нужен при доменном DSL: несколько `bind`-перегрузок, накопление состояния или возврат доменного типа вместо `Either`.
- Билдер — тонкая обёртка над `Raise<E>`: делегирует `raise`, не содержит бизнес-логику.
- `bind`/`ensure` снабжаются `contract`, чтобы компилятор знал инвариант.
- Если inline-билдер обращается к конструктору, конструктор — `@PublishedApi internal`.
- `recover`/`either` преобразует `raise` в доменный результат.
- Для generic `bind` вне конкретного билдера — `context(raise: SingletonRaise<E>)`.
- В билдере не бросаются исключения и не возвращается `null`; ошибка — это `raise`.
- Не плодить билдеры: один на доменную задачу.

```kotlin
class ValidationRaise @PublishedApi internal constructor(
    private val raise: Raise<Error>,
) : Raise<Error> by raise {

    fun ensure(condition: Boolean) {
        contract { returns() implies condition }
        if (!condition) raise(Error.Invalid)
    }

    fun <A> A?.bind(): A {
        contract { returns() implies (this@bind != null) }
        return this ?: raise(Error.Missing)
    }
}

inline fun <A> validate(
    block: ValidationRaise.() -> A,
): Either<Error, A> {
    contract { callsInPlace(block, InvocationKind.AT_MOST_ONCE) }
    return either {
        val raise = ValidationRaise(this)
        raise.block()
    }
}
```

`contract` в `bind`/`ensure` — низкоуровневый инструмент билдера. В обычном коде после проверки всё равно явно присваивай значение, а не полагайся на smart cast.

---

# Имена, API и структура

- Доменные примитивы — `@JvmInline value class`.
- Публичный API не принимает сырые `Int`/`Float`/`Double` вместо доменного типа.
- Простые функции и свойства — expression body.
- Именованные аргументы и trailing comma — обязательны.
- Ссылки на функции и конструкторы предпочтительнее лямбд, если читаются естественнее.
- Расширения — в `XxxExt.kt`. Интерфейс и его расширения — разные файлы.
- Парсеры, мапперы, константы и фабрики — в `companion object`.
- Операторы — только для естественных доменных операций.
- Видимость минимальная: `private`/`internal` по умолчанию.
- Устаревший API — `@Deprecated(level = DeprecationLevel.ERROR)`.

**Хорошо:**
```kotlin
@JvmInline
value class Tone private constructor(val raw: Double) {
    companion object {
        fun create(raw: Double): Either<Error, Tone> = either {
            ensure(raw in 0.0..100.0) { Error.ToneOutOfRange(raw) }
            Tone(raw)
        }
    }
}
```

**Плохо:**
```kotlin
fun plus(a: Amount, b: Amount): Amount
```

**Хорошо:**
```kotlin
operator fun Amount.plus(other: Amount): Amount
```

## Деструктуризация

Для проектов на Kotlin 2.5+. Разрешена только именованная деструктуризация.

**Плохо:**
```kotlin
val (newValue, result) = block(...)
mapValues { (value) -> ... }
for ((key, value) in map) { ... }
```

**Хорошо:**
```kotlin
(val newValue = first, val result = second) = block(...)
mapValues { (val value) -> ... }
for ((val key, val value) in map) { ... }
```

- Позиционная деструктуризация запрещена: порядок не должен нести смысл.
- Короткая форма `val (a, b)` по умолчанию позиционная — не использовать.
- Если позиционная кажется удобной, у типа плохие имена компонентов или его стоит заменить на именованный тип.
- Правило действует для объявлений, лямбд и циклов.

## Промежуточные значения

- Если цепочка длиннее пары шагов или повторяет receiver, вынеси `val` или `private val ... get()`.
- Имя промежуточного значения должно объяснять его смысл, а не повторять тип.
- Не прячь смысл в длинной цепочке вызовов и повторных `this@...`.

**Хорошо:**
```kotlin
private val source: Setting<Option<T>, T>
    get() = this@withDefault

val transformedOption = option.map(mapper.direct)
(val newValue = first, val result = second) = block(transformedOption)
val transformedNewValue = mapper.reverse(newValue)
```

## Именование

| Суффикс | Значение |
|---|---|
| `...OrNull` | nullable-результат |
| `...OrNone` | `Option` |
| `...OrElse` | значение с fallback |
| `...OrThrow` | значение или исключение |
| `...Px`, `...Dp`, `...Millis` | единицы измерения |
| `...Raw` | сырое значение внутри value class |

---

# Простота, комментарии и тесты

## Простота

- Написать сложный код просто. Написать простой — сложно.
- Сложный код упрощается: переименовать, вынести, разбить.
- Уменьшай вложенность ранними выходами через `if`/guard clause, а не через `fold*`.
- Не оборачивай весь метод в `if`, если можно выйти в начале.
- По умолчанию — строгое типобезопасное решение. Ослабление строгости — редкое исключение с причиной.
- Не добавляй церемонию: `inline`/`noinline`, дополнительные слои, наследование и «абстракции на будущее» — только если убирают реальную сложность.
- `typealias` — исключение: он добавляет новую сущность и когнитивную нагрузку. Допустим, только если заменяет значительный объём кода. Не добавлять без явного согласования с пользователем.
- Новый код должен выглядеть как окружающий; личный вкус уступает последовательности.

**Плохо:**
```kotlin
fun process(items: List<Item>): Result {
    if (items.isNotEmpty()) {
        val item = items.first()
        if (item.isValid) {
            return Result.Success(item)
        }
    }
    return Result.Empty
}
```

**Хорошо:**
```kotlin
fun process(items: List<Item>): Result {
    if (items.isEmpty()) {
        return Result.Empty
    }

    val item = items.first()
    if (!item.isValid) {
        return Result.Invalid(item)
    }

    return Result.Success(item)
}
```

## Комментарии

- Комментарии и KDoc запрещены. Не пиши `//`, `/* */`, `/** */`.
- Если хочется объяснить «что» или «как» — перепиши код: имя, тип, декомпозиция.
- Единственное исключение — короткий комментарий «почему» для неочевидного внешнего ограничения.
- Закомментированный код, баннеры и `TODO` без контекста запрещены.

## Тесты

Пиши код так, чтобы тестировать было нечего. Правильность должна следовать из типов, структуры и имён, а не из проверок.

Правила не обязывают писать тесты. Отсутствие тестов не является нарушением. Тест — допустимый инструмент, но не цель и не замена ясности.

Тест уместен там, где контракт не выражается типами:

- IO, БД, сеть, время, конкурентность, внешний API, сериализация, миграции;
- бизнес-правило, формат протокола, краевой случай;
- регрессия наблюдаемого поведения;
- сценарий использования.

Тест неуместен, если он проверяет локальный инвариант, который выражается типами, пересказывает реализацию или существует ради покрытия.

---

# Использование `commons`

Правила для проектов, где подключён `commons`.

## Подключение

Основной способ — `org.hnau.plugin.settings` и `hnau.plugins.ksp`. В этом случае генераторы `commons` (`@Fold`, `@EnumValues`, `@SealUp`, `@Pipe`) подключаются автоматически. Явные зависимости `commons-gen-*` не нужны.

`settings.gradle.kts`:

```kotlin
plugins {
    id("org.hnau.plugin.settings") version "<version>"
}
```

Модуль:

```kotlin
plugins {
    id(hnau.plugins.ksp.get().pluginId)
}
```

Зависимости `commons` подключаются через каталог `hnau.commons.*`:

```kotlin
dependencies {
    implementation(hnau.commons.app.model)
    implementation(hnau.commons.app.projector)
}
```

Ручное подключение — только если проект не использует `org.hnau.plugin.settings`:

```kotlin
plugins {
    id("com.google.devtools.ksp")
}

dependencies {
    implementation("org.hnau.commons:commons-gen-fold-annotations:<version>")
    implementation("org.hnau.commons:commons-gen-enumvalues-annotations:<version>")
    ksp("org.hnau.commons:commons-gen-fold-processor:<version>")
    ksp("org.hnau.commons:commons-gen-enumvalues-processor:<version>")
}
```

Для KMP в ручном варианте используется `kspCommonMainMetadata(...)`.

Если есть свой `sealed`/`enum`, а KSP не подключён — не пиши `when`, подключи процессор.

## `@Fold`

```kotlin
@Fold
sealed interface Drawable {
    data class Text(val text: String) : Drawable
    data object Empty : Drawable
}
```

```kotlin
val description: String = drawable.fold(
    ifText = ::it,
    ifEmpty = { "empty" },
)
```

- `@Fold` — на каждый свой `sealed`/`enum`.
- Прямые наследники: `data class` → параметры конструктора, `data object` → без параметров, обычный `class` → весь объект.
- Ручную `fold` не писать; при добавлении `@Fold` удалить старую.
- `fold` — по умолчанию; `foldRaw` — только если нужен весь вариант.
- Именованные аргументы, порядок вариантов, trailing comma.
- `else` в `fold` невозможен.
- Сгенерированный `<Type>_Fold.kt` не редактируется.

Параметры добавляются только при необходимости:

- `nonEmptyEntries = true` — только `enum` с `companion object`;
- `ordinal = true`, `name = true` — только `sealed`, если эти значения реально нужны.

## `@EnumValues`

```kotlin
@Fold
@EnumValues
enum class Side {
    Start, Top, End, Bottom;

    companion object
}
```

`companion object` обязателен.

## Кодогенерация

- `@Fold` — `fold`/`foldRaw`.
- `@EnumValues` — значения и мапперы для `enum`.
- `@SealUp` + `@Variant` — собственный `sealed` вокруг набора типов.
- `@Pipe` — dependency injection; `fromArguments`/`fromInputs` управляют генерацией публичной точки входа.

Сгенерированный код не редактируется вручную.

## `@Pipe`

`@Pipe` — dependency injection для любого слоя программы: composition root, база данных, processor, server, client, UI, модели, презентеры. Он не привязан к `CoroutineScope`, `Skeleton` или application-моделям — это лишь один из вариантов использования.

`Dependencies` объявляется рядом с потребителем, обычно вложенным:

```kotlin
class UsersProcessor(
    private val dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {
        val dbAccessor: DBAccessor
        val settings: Settings
    }
}
```

- `@Pipe` ставится только на `interface`.
- `val` — зависимости текущего уровня; `fun` — зависимости вложенных уровней графа.
- В одном `Dependencies` не должно быть двух свойств одного типа.
- В одной фабричной функции не должно быть двух параметров одного типа.
- Возвращаемый тип фабричной функции должен быть классом/интерфейсом с реализацией `@Pipe`.
- Генератор разворачивает дерево зависимостей: внешние входы передаются в корень, а листья получают их автоматически.
- Ручная реализация `Dependencies` и ручная сборка графа запрещены.
- Сгенерированный `...Impl` не редактируется вручную.
- Generic `@Pipe`-интерфейсы не поддерживаются.

Тип-ключевание — осознанное ограничение: один тип = одна роль в графе. Если нужны две разные сущности одного типа, это сигнал ввести разные доменные типы (`value class`), вынести значение в параметр фабричного метода или развести графы по модулям.

### Режимы генерации

Видимость сгенерированных `...Impl` и `impl`/`to...` наследуется от исходного интерфейса. `...Inputs` всегда публичный.

По умолчанию генерируется только `...Impl` — этого достаточно для внутренней сборки графа.

#### `fromArguments = true`

Генерирует публичную точку входа для ручной сборки графа:

```kotlin
@Pipe(fromArguments = true)
interface AppDependencies {
    val dbFile: File
    val settings: Settings

    fun usersProcessor(
        dbAccessor: DBAccessor,
    ): UsersProcessor.Dependencies

    companion object
}
```

```kotlin
val dependencies = AppDependencies.impl(
    dbFile = dbFile,
    settings = settings,
)
```

- требует `companion object`, иначе ошибка KSP;
- без аргументов генерируется `val AppDependencies.Companion.impl`;
- с аргументами — `fun AppDependencies.Companion.impl(...)`;
- вызов разрешён только в composition root.

#### `fromInputs = true`

Генерирует публичный плоский набор внешних зависимостей и преобразование из него. Companion object не требуется:

```kotlin
@Pipe(fromInputs = true)
interface ClientDependencies {
    val httpClient: HttpClient
    val serverUrl: String
}
```

```kotlin
val dependencies = ClientDependenciesInputs(
    httpClient = httpClient,
    serverUrl = serverUrl,
).toClientDependencies()
```

- `...Inputs` — `data class` с аргументами; без аргументов — обычный `class`;
- `...Inputs.to<ИмяИнтерфейса>()` имеет видимость исходного интерфейса;
- для использования из другого модуля интерфейс должен быть `public`;
- все внешние типы в `Inputs` должны быть `public`, иначе ошибка KSP.

Флаги независимы и могут использоваться вместе. Пустой список зависимостей допустим: тогда `...Impl` — обычный `class`, а не `data class`.

### Межмодульная граница

`@Pipe` не должен протекать наружу внутренним деревом зависимостей. Публичный API модуля — это его модели/сервисы и явный вход:

- внутренний граф: `Dependencies` и сгенерированные `...Impl`/`impl` объявляются `internal`;
- публичная граница: `public`-фасад с `fromInputs`, возвращающий только публичные входные типы, или публичная фабрика;
- публичный конструктор/фабрика не должны принимать `internal`-`Dependencies`.

Если фабричный метод одного модуля возвращает `Dependencies` из другого модуля, сгенерированный `...Impl` ищется в зависимом модуле. Это работает, пока интерфейс и его `Impl` публичны; `internal`-зависимости не пересекают границу модуля.

`fromInputs` удобно использовать как публичный вход в модуль: снаружи виден только `Inputs` с публичными входами, а Pipe-граф остаётся внутренним. Если сам `Dependencies` объявлен `internal`, преобразование `to...` тоже `internal` — тогда его вызывает публичная фабрика или конструктор самого модуля, принимающий `Inputs`.

## `@SealUp`

`@SealUp` строит собственный `sealed`-интерфейс вокруг набора существующих типов. Это не замена `@Fold` для своих `sealed`, а способ закрыть набор чужих/разрозненных типов.

```kotlin
@SealUp(
    variants = [
        Variant(type = DateProjector.Page::class, identifier = "date"),
        Variant(type = CommentProjector.Page::class, identifier = "comment"),
    ],
    wrappedValuePropertyName = "projector",
    sealedInterfaceName = "PageProjectorPart",
)
interface Part {

    @Composable
    fun Content(
        modifier: Modifier = Modifier,
        contentPadding: PaddingValues,
    )

    companion object
}
```

```kotlin
val part: PageProjectorPart = Part.date(dateProjectorPage)

val content = part.fold(
    ifDate = { page -> page.Content(...) },
    ifComment = { page -> page.Content(...) },
)
```

- `Variant.type` — класс или `object`; для `interface` используйте другой тип-обёртку.
- `identifier` задаёт имя варианта, имя фабрики и лямбды `if<Identifier>`.
- По умолчанию `identifier` — имя типа с маленькой первой буквы.
- `wrapperClassName` по умолчанию — `identifier` с заглавной первой буквы.
- `wrappedValuePropertyName` — имя свойства с обёрнутым значением; можно переопределить в `Variant`.
- `sealedInterfaceName` по умолчанию — `<Parent>Sealed`.
- Общие члены интерфейса делегируются обёрнутому значению в сгенерированных вариантах.
- `factoryMethods = true` создаёт фабрики в `Part.Companion`.
- `fold = true` создаёт `fold`; `ordinal` по умолчанию `true`, `name` — только если нужен.
- `serializable = true` и `Variant.serialName` — для сериализуемых объединений.
- `@SealUp` не использовать для собственного `sealed`/`enum`: там нужен `@Fold`.

---

# Вопросы к себе

1. Может ли неверное состояние быть выражено?
2. Ветвление идёт по вариантам, а не по проверкам типов?
3. Ошибка находится в типе результата, а не в исключении?
4. Mutable state локализован и атомарен?
5. Код читается без комментариев?
6. Нет ли церемонии и абстракции «на будущее»?
7. Имена и промежуточные значения объясняют смысл?
8. У данных один источник истины?
