# Правила написания Kotlin-кода

Документ для людей и агентов. Применим к любому Kotlin-коду.

Если проект использует `commons`, действует раздел «Использование `commons`».

Примеры помечены словами **Плохо** и **Хорошо**.

---

# Принципы

## 1. Корректность — ответственность компилятора

- Инварианты выражаются типами, а не документацией.
- Невозможные состояния не должны быть выразимы.
- Поле, имеющее смысл только в одном варианте, должно жить в этом варианте.
- Флаг, который вычисляется из другого поля, не хранится.
- Если все варианты `sealed` хранят одно и то же поле, оно выносится во внешний `data class`, а `sealed` описывает только различие.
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

**Общие поля вариантов**

**Плохо:**
```kotlin
sealed interface Page<T> {
    data class Last<T>(val items: List<T>) : Page<T>
    data class More<T>(val items: List<T>, val nextCursor: Cursor) : Page<T>
}
```

Оба варианта повторяют `items`. Если поле есть во всех вариантах, это уже не различие вариантов, а общие данные.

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

Ожидаемая невалидность возвращается как ошибка. Исключение не бросается.

### Конструкторы и превратники

- Конструктор не возвращает значение и не может сообщить об ошибке. Поэтому валидация всегда в фабричной функции `create(raw): Either<Error, T>`.
- Total-функция, которая возвращает обычный `T`, тоже не может быть превратником: она принимает только валидный вход.
- Функция, возвращающая `Either`/`Option`, может сама быть превратником: `either { val input = parse(raw).bind(); ... }`.
- Отдельный `parse` нужен, когда граница общая для нескольких функций или парсинг сложный.
- Не создавай превратник ради церемонии: если вход уже валиден по типу, он не нужен.

---

## 2. Ветвление — по вариантам, а не по проверкам типов

- Выбор значения — только через исчерпывающую свёртку (`fold`).
- В `fold` каждая ветка должна быть осмысленной; `null`/`Unit` только ради исчерпываемости — сигнал пересмотреть модель.
- Если на участке нужен только один вариант, скорее всего, туда должен приходить более узкий тип.
- `if` разрешён для управления потоком: ранний выход, циклы, `require`, Compose-присутствие.
- Для раннего выхода `if`/guard clause лучше, чем `fold*`: `fold*` выбирает значение, `if` управляет потоком.
- Тело `if`/`else` всегда в фигурных скобках, даже для одной строки.
- `when` по своим `sealed`/`enum` запрещён.
- `is`, `as`, `as?` запрещены.
- `castOrNull`/`castOrElse`/`castOrThrow` запрещены как замена ветвлению: это `when` с одним вариантом и `else`, новый вариант не подсвечивается.
- Приведение типов — только на границе (парсинг/десериализация) через парсер или маппер, возвращающий `Either`.
- `when` должен быть исчерпывающим; `else` не закрывает будущие варианты.
- Для `Boolean` и nullable — тоже свёртка, а не `if`.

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

val foo = value.castOrNull<Foo>() ?: return
val foo = value.castOrElse { error("Expected Foo, got $value") }
val foo = value.castOrThrow<Foo>()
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

Все варианты участвуют в результате. При добавлении `Event.Scrolled` компилятор потребует обработать новый вариант.

**Запах:**
```kotlin
val clickedOrNull: Clicked? = event.fold(
    ifClicked = ::it,
    ifTyped = { null },
)
```

Если ветка возвращает `null` или `Unit` только чтобы `fold` сошёлся, вероятно, модель выбрана неверно:

- на этот участок должен приходить более узкий тип;
- либо поведение должно жить в самом `sealed`-типе, а не в месте вызова.

**Плохо:**
```kotlin
valueOrNull.foldNullable(
    ifNull = { return },
    ifNotNull = { value -> value },
)
```

**Плохо:**
```kotlin
if (valueOrNull != null) {
    use(valueOrNull.someProperty)
}
```

**Хорошо:**
```kotlin
val value = valueOrNull ?: return
use(value.someProperty)
```

**Хорошо:**
```kotlin
if (!enabled) {
    return this
}
if (items.isEmpty()) {
    return emptyList()
}
if (visible) {
    Text("Hello")
}
```

`when { ... }` допустим для 3+ взаимно исключающих условий и для value-based диспетчеризации:

**Хорошо:**
```kotlin
operator fun RGBABytes.get(index: Int): UByte = when (index) {
    0 -> r
    1 -> g
    2 -> b
    3 -> a
    else -> throw IndexOutOfBoundsException(...)
}
```

---

## 3. Nullable и отсутствие значения

- Nullable — для локальной необязательности.
- Если отсутствие значения часть домена — `Option`/`Either`/`Result`.
- `!!` запрещён.
- Не полагаться на smart cast: после проверки явно присваивать в локальную переменную или использовать `?: return`.
- Если нужен только выход при `null` — `val value = valueOrNull ?: return`.
- `?:` — только тривиальный fallback.
- `?.let` — только «преобразовать, если есть», без `else`.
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

**Хорошо:**
```kotlin
val index = items.indexOf(item).takeIf { it >= 0 } ?: return
val max = items.maxOfOrNull(Selector::value) ?: 0
val title = userOrNull?.let(User::displayName)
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

---

## 4. Ошибки и валидация

- Ожидаемые ошибки — в типе результата (`Result`, `Either`, `Option`), а не в исключениях.
- Невалидный ввод и внешние данные возвращаются как ошибка, а не через `require`/`check`.
- Исключения — только для программных ошибок и невозможных состояний.
- `require`/`check`/`error` допустимы только когда нарушение означает баг в коде, а не ожидаемую невалидность.
- Ошибка содержит контекст: что не так и где.
- Молчаливые деградации (`null`, пустое значение, «дефолт» при невалидных данных) запрещены.
- Валидация — на входе: **parse, don't validate**.
- Многошаговые проверки — `Raise`/`bind`, а не цепочка `if`.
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
fun createUser(name: String?, age: Int?): User? {
    if (name == null) {
        return null
    }
    if (age == null) {
        return null
    }
    return User(name, age)
}
```

**Хорошо:**
```kotlin
fun createUser(name: String?, age: Int?): Either<Error, User> = either {
    User(
        name = ensureNotNull(name) { Error.MissingName },
        age = ensureNotNull(age) { Error.MissingAge },
    )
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

### Raise-билдеры

- `either {}` / `Raise` — по умолчанию для ожидаемых ошибок.
- Свой raise-билдер нужен, когда появляется доменный DSL: несколько `bind`-перегрузок, накопление состояния или возврат доменного типа вместо `Either`.
- Билдер — тонкая обёртка над `Raise<E>`: делегирует `raise`, не содержит бизнес-логики.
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

## 5. Данные, чистота и зависимости

- `val`, `data class`, `copy`; `var` — только локально.
- Варианты без данных — `data object`.
- Публичные коллекции неизменяемы снаружи.
- Пустота невозможна по домену → `NonEmptyList`/`NonEmptySet`.
- Мутации изолированы в `StateFlow` и других mutable-обёртках, а не размазаны по коду.
- Бизнес-логика — чистые функции и композиция.
- Время, ID, IO передаются как зависимости.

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

---

## 6. API, именование и структура

- Доменные примитивы — `@JvmInline value class`.
- Публичный API не принимает сырые `Int`/`Float`/`Double` вместо доменного типа.
- Простые функции и свойства — expression body.
- Именованные аргументы и trailing comma — обязательны.
- Ссылки на функции предпочтительнее лямбд при совпадении сигнатур.
- Расширения — в `XxxExt.kt`.
- Парсеры, мапперы, константы и фабрики — в `companion object`.
- Операторы — только для естественных доменных операций.
- Видимость минимальная: `private`/`internal` по умолчанию.
- Устаревший API — `@Deprecated(level = ERROR)`.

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

**Хорошо:**
```kotlin
map(User::displayName)
fold(
    ifReady = ::Ready,
    ifSome = Some::value,
)
```

Именование:

| Суффикс | Значение |
|---|---|
| `...OrNull` | nullable-результат |
| `...OrNone` | `Option` |
| `...OrElse` | значение с fallback |
| `...OrThrow` | значение или исключение |
| `...Px`, `...Dp`, `...Millis` | единицы измерения |
| `...Raw` | сырое значение внутри value class |

---

## 7. Комментарии, тесты и простота

### Комментарии

- Комментарии и KDoc запрещены. Не пиши `//`, `/* */`, `/** */`.
- KDoc для публичного API — не исключение.
- Если хочется объяснить «что» или «как» — перепиши код: имя, тип, декомпозиция.
- Единственное исключение — короткий комментарий «почему» для неочевидного внешнего ограничения.
- Закомментированный код, баннеры и `TODO` без контекста запрещены.

**Плохо:**
```kotlin
// Увеличиваем счётчик на 1
counter++
```

**Хорошо:**
```kotlin
// Сервер возвращает 0 для неизвестного id.
if (id == 0) {
    return null
}
```

**Плохо:**
```kotlin
// Если пользователь найден, берём его имя, иначе null
val name = userOrNull?.let(User::name)
```

**Хорошо:**
```kotlin
val name = userOrNull?.let(User::name)
```

### Простота
- Написать сложный код просто. Написать простой — сложно.
- Сложный код упрощается: переименовать, вынести, разбить.
- Уменьшай вложенность: ранний выход через `if`/guard clause предпочтительнее глубокой вложенности.
- Ранний выход — через `if`, а не через `fold*`.
- Не оборачивай весь метод в `if`, если можно выйти в начале.
- По умолчанию — строгое типобезопасное решение.
- Ослабление строгости — редкое исключение с причиной.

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

### Тесты

Пиши код так, чтобы тестировать было нечего. Это главный ориентир: правильность должна следовать из типов, структуры и имён, а не из проверок.
Правила не обязывают писать тесты. Отсутствие тестов не является нарушением. Тест — допустимый инструмент, но не цель и не замена ясности.
Если появилось желание написать тест — сначала упрости код и типы. Тест остаётся уместным только там, где язык не может выразить контракт.

Тест неуместен, если:
- он проверяет локальный инвариант, который выражается типами;
- он проверяет геттер, очевидное преобразование или пересказывает реализацию;
- он нужен только чтобы понять, что делает маленькая чистая функция;
- он существует ради покрытия или чтобы оправдать сложную структуру.

Тест допустим (но решение остаётся за автором), если:
- поведение лежит на границе: IO, БД, сеть, время, конкурентность, внешний API, сериализация, миграции;
- контракт не выражается типами: бизнес-правило, формат протокола, краевой случай;
- нужно зафиксировать регрессию наблюдаемого поведения;
- нужно зафиксировать сценарий использования.
---

# Использование `commons`

Правила для проектов, где подключён `commons`.

---

## 1. `@Fold`

### 1.1. Подключение

Основной способ — как в `PinFin`: используется `org.hnau.plugin.settings` и `hnau.plugins.ksp`. В этом случае все генераторы `commons` (`@Fold`, `@EnumValues`, `@SealUp`, `@Pipe`) подключаются автоматически. Явные зависимости `commons-gen-*` не нужны.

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

Если есть свой `sealed`/`enum`, а KSP не подключён — **не писать `when`**, а подключить процессор.

### 1.2. Использование

**Хорошо:**
```kotlin
@Fold
sealed interface Drawable {
    data class Text(val text: String) : Drawable
    data object Empty : Drawable
}
```

**Хорошо:**
```kotlin
val description: String = drawable.fold(
    ifText = ::it,
    ifEmpty = { "empty" },
)
```

Правила:

- `@Fold` — на каждый свой `sealed`/`enum`.
- Прямые наследники: `data class` → параметры конструктора, `data object` → без параметров, обычный `class` → весь объект.
- Ручную `fold` не писать; при добавлении `@Fold` удалить старую.
- `fold` — по умолчанию; `foldRaw` — только если нужен весь вариант.
- Именованные аргументы, порядок вариантов, trailing comma.
- `else` в `fold` невозможен.

### 1.3. Параметры `@Fold`

**Хорошо:**
```kotlin
@Fold
sealed interface ScreenPart {
    data object Main : ScreenPart
    data object Settings : ScreenPart
}
```

Параметры добавляются только при необходимости:

- `nonEmptyEntries = true` — только `enum` с `companion object`.
- `ordinal = true`, `name = true` — только `sealed`, если эти значения реально нужны.
- Сгенерированный `<Type>_Fold.kt` не редактируется.

### 1.4. `@EnumValues`

**Хорошо:**
```kotlin
@Fold
@EnumValues
enum class Side {
    Start, Top, End, Bottom;

    companion object
}
```

`companion object` обязателен.

### 1.5. Кодогенерация

- `@Fold` — `fold`/`foldRaw`.
- `@EnumValues` — значения и мапперы для `enum`.
- `@SealUp` + `@Variant` — собственный `sealed` вокруг набора типов.
- `@Pipe` — dependency injection.

Сгенерированный код не редактируется вручную.

#### `@Pipe`

`@Pipe` — только для `interface`. `Dependencies` объявляется рядом с потребителем, обычно вложенным:

```kotlin
class TransactionModel(
    private val scope: CoroutineScope,
    private val dependencies: Dependencies,
    private val skeleton: Skeleton,
) {

    @Pipe
    interface Dependencies {
        val budgetRepository: BudgetRepository

        fun comment(): CommentModel.Dependencies
        fun type(): TypeModel.Dependencies

        companion object
    }
}
```

`companion object` нужен, чтобы генератор создал `Dependencies.impl(...)`.

```kotlin
val model = TransactionModel(
    scope = scope,
    dependencies = TransactionModel.Dependencies.impl(
        budgetRepository = budgetRepository,
        // зависимости comment() и type() разворачиваются генератором
    ),
    skeleton = skeleton,
)
```

Правила:

- `@Pipe` ставится только на `interface`.
- `val` — зависимости, которые нужны текущему уровню.
- `fun` — зависимости вложенных уровней (дочерних компонентов).
- `CoroutineScope` и `Skeleton` передаются аргументами конструктора, а не через `Dependencies`.
- В одном `Dependencies` не должно быть двух свойств одного типа.
- В одной фабричной функции не должно быть двух параметров одного типа.
- Возвращаемый тип фабричной функции должен быть классом/интерфейсом с реализацией `@Pipe`.
- `Dependencies.impl(...)` вызывается только в composition root.
- Ручная реализация `Dependencies` и ручная сборка графа запрещены.
- Генератор разворачивает дерево зависимостей: в `impl` передаются значения для текущего уровня и всех вложенных `fun`-зависимостей.

#### `@SealUp`

`@SealUp` строит собственный `sealed`-интерфейс вокруг набора существующих типов. Это не замена `@Fold` для своих `sealed`-типов, а способ закрыть набор чужих/разрозненных типов.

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

Использование:

```kotlin
val part: PageProjectorPart = Part.date(dateProjectorPage)

val content = part.fold(
    ifDate = { page -> page.Content(...) },
    ifComment = { page -> page.Content(...) },
)
```

Правила:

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

## 2. Nullable и Boolean

| Задача | API |
|---|---|
| обе ветки nullable | `foldNullable` |
| только null-ветка | `ifNull` |
| две ветки `Boolean` | `foldBoolean` |
| одна ветка `Boolean` | `ifTrue` / `ifFalse` |

**Хорошо:**
```kotlin
userOrNull.foldNullable(
    ifNull = { "anonymous" },
    ifNotNull = { user -> user.name },
)
```

**Хорошо:**
```kotlin
valueOrNull.ifNull {
    log("missing")
    createDefault()
}
```

**Хорошо:**
```kotlin
isSelected.foldBoolean(
    ifTrue = { indicatorContentColor },
    ifFalse = { contentColor },
)
```

**Хорошо:**
```kotlin
isFocused.ifTrue {
    launch { bringIntoViewRequester.bringIntoView() }
}
```

`?:` разрешён только для `return`, `throw`, `error(...)`, литерала или простой константы. `ifTrue`/`ifFalse` возвращают `R?`; если нужен non-null — `foldBoolean`, а не `!!`.

---

## 3. Модели, ошибки и сериализация

- Доменные примитивы — `value class` с приватным конструктором и `create`.
- Ожидаемые ошибки — `Result`, `Either`, `Option`, `Loadable`.
- Многошаговая валидация — `Raise` + `bind`.
- Диапазоны — `requireInRange`.
- Невозможное — `throwThisShouldNeverHappenError`.
- Сериализуемые модели — иммутабельные `data class`.
- `@SerialName` — только при отличии от доменного имени.
- Кастомные сериализаторы — `MappingKSerializer` и `Mapper`.

**Хорошо:**
```kotlin
fun createUser(name: String?, age: Int?): Either<Error, User> = either {
    User(
        name = ensureNotNull(name) { Error.MissingName },
        age = ensureNotNull(age) { Error.MissingAge },
    )
}
```

В `commons` этот же паттерн используется в `editable {}` для доменного состояния `Editable`:

```kotlin
sealed interface Editable<out T> {
    data object Incorrect : Editable<Nothing>
    data class Value<out T>(
        val value: T,
        val changed: Boolean,
    ) : Editable<T>
}
```

- `editable {}` делегирует `Raise<Editable.Incorrect>`;
- `bind` определён для `Editable`, `Option` и nullable;
- `ensure` и `bind` используют `contract`;
- `recover` превращает `raise` в `Editable.Incorrect`;
- факт изменения накапливается внутри билдера и попадает в `Value.changed`;
- `context(raise: SingletonRaise<E>)` даёт generic `bind` вне конкретного билдера.

```kotlin
val user: Editable<User> = editable {
    User(
        name = nameOrNull.bind(),
        age = ageOrNone.bind(),
    )
}
```

Где `nameOrNull: String?`, `ageOrNone: Option<Int>`. Если любой `bind()` не проходит, результат — `Editable.Incorrect`. Иначе — `Editable.Value` с накопленным `changed`.

Это тот же паттерн, что `ValidationRaise` выше: тонкая обёртка над `Raise`, доменные `bind`, контракты и преобразование ошибки в доменный результат.

---

## 4. Внешние `sealed` и `enum`

Если у типа уже есть `fold` (`Option`, `Either`, `Ior`, `Result`, `Loadable`) — использовать его.

Иначе — один локальный адаптер:

**Хорошо:**
```kotlin
inline fun <R> LayoutDirection.fold(
    ifLtr: () -> R,
    ifRtl: () -> R,
): R = when (this) {
    LayoutDirection.Ltr -> ifLtr()
    LayoutDirection.Rtl -> ifRtl()
}
```

- Имя `fold`, параметры `if<Вариант>`.
- Файл `XxxExt.kt`.
- Второго `when` по этому типу быть не должно.

---

## 5. Где допустимы `when` и `if`

`when`:

- внутри `foldNullable`, `foldBoolean`;
- в локальных `fold`-адаптерах;
- в value-based диспетчеризации;
- в сгенерированном коде.

`if`:

- guard clauses и ранние выходы;
- `require`/`check`/`assert`;
- циклы;
- Compose-присутствие;
- сгенерированный код.

## 6. Миграция и чек-лист

- Новый код — строго по правилам.
- Старый файл — мигрировать только затронутые места.
- Не оставлять одновременно `@Fold` и ручную `fold`.
- Не оставлять `when` по типу, для которого уже есть `fold`.
- Старый API — `@Deprecated(level = ERROR)`.

Чек-лист `commons`:

1. Проект использует `org.hnau.plugin.settings` + `hnau.plugins.ksp`; генераторы commons подключены автоматически.
2. KSP подключён; для своих `sealed`/`enum` используется `@Fold`.
3. Нет ручной `fold` одновременно с `@Fold`.
4. Нет `when` по типу, для которого уже есть `fold`.
5. Сгенерированный `<Type>_Fold.kt` не редактируется вручную.
6. `@EnumValues` используется вместе с `companion object`.
7. Для внешних `sealed`/`enum` есть один локальный `fold`-адаптер.
8. `Dependencies` объявлены через вложенный `@Pipe interface`, `impl` вызывается только в composition root.
9. `@SealUp` используется для объединения page/projector-типов, а не ручной `when`.
10. Проект собирается: `fold` появляются на этапе KSP.

---

# Чек-лист

1. В диффе нет `if (`, `when (`, `?:`, `?.let`, `is `, `as `, `as?`, `castOr*`, `!!`.
2. `if` остался только для управления потоком.
3. Выбор значения — через `fold`/`foldBoolean`/`foldNullable`.
4. Свои `sealed`/`enum` обрабатываются исчерпывающе, без `else`.
5. В `fold` все ветки осмысленны, без заглушек `null`/`Unit`.
6. `is`/`as`/`as?`/`castOr*` не используются.
7. Состояния — не флаги, не строки, не nullable-поля.
8. Общие поля не дублируются по вариантам `sealed`.
9. Величины с инвариантом — `value class`.
10. Варианты без данных — `data object`.
11. Публичный API не позволяет невалидное состояние.
12. Невалидный ввод возвращается как ошибка, а не через `require`/исключение.
13. Устаревшее — `@Deprecated(level = ERROR)`.
14. Сериализация не диктует доменные имена и не добавляет `var`.
15. Пустота невозможна — `NonEmptyList`/`NonEmptySet`.
16. Валидация — на входе (parse, don't validate).
17. Время, ID, IO — зависимости.
18. Видимость — минимальная.
19. Операторы — сохраняют инварианты.
20. Повторяющийся паттерн — кодогенерация.
21. Нет `//`, `/* */`, `/** */`, кроме короткого «почему» для внешнего ограничения.
22. Лямбды заменены на ссылки на функции, где возможно.
23. Вложенность уменьшена ранними выходами через `if`, а не через `fold*`.
24. Тело `if`/`else` всегда в фигурных скобках.
25. Нет опоры на smart cast: после проверки — явное присваивание или `?: return`.
26. Свой raise-билдер — только для доменного DSL; делегирует `Raise`, использует `contract` и `recover`.
27. Код написан так, чтобы тестировать было нечего; тесты — только для границ и контрактов.
28. Валидация конструктора — в фабричном `create`; total-функция принимает только валидный вход и не парсит его.
