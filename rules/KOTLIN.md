# Общие правила написания кода

"Компилируется, значит работает корректно" - наш девиз.

## Корректность на этапе компиляции

### Минимизация контекста
Код должен быть корректен в любом контексте, в котором он может работать. Для проверки корректности кода не нужно смотреть места его использования. Заодно это облегчает чтение и понимание кода.
Код должен быть написан так, что бы компилятор не позволял его использовать некорректно
Программные сущности должны корректно работать во всех контекстах, в которых они могут существовать. Нельзя полагаться на то, что сущность будет существовать в каком-то определённом контексте


**Корректность с момента создания.** Нельзя полагаться на то, что после создания сущности её будут донастраивать или вызывать какие-то её методы.  
**Плохо:** `val server = Server(config); server.start()`  
**Хорошо:**
```kotlin
Server(
    config = config,
    scope = scope,
)
```

**Инварианты аргументов.** Функции (в том числе конструкторы классов) должны корректно обрабатывать все возможные инварианты аргументов.  
**Плохо:** `fun draw(coords: FloatArray)` — ожидает чётное число координат и пары x/y  
**Хорошо:**
```kotlin
data class Point(
    val x: Float,
    val y: Float,
)

fun draw(points: List<Point>)
```

### Parse, don't validate
Если мы просто проверили значение на входе, то потом при использовании нам нужно об этом помнить. Если же мы смогли получить значение более узкого типа, то компилятор сам будет гарантировать корректность.  
**Плохо:** `if (items.isNotEmpty()) { handle(items.first()) }`  
**Хорошо:** `items.toNonEmptyListOrNull()?.head`

К тому же есть опасность, что при последующем изменении кода между проверкой значения и его использованием будет добавлен код, который сделает проверку бесполезной. Например, после проверки списка на непустоту его ещё отфильтруют.

### Невозможные состояния
Невозможные (с точки зрения бизнес-логики) состояния должны быть невыразимы на уровне типов. Пусть лучше компилятор гарантирует, что значения и состояния корректны, чем пытаться понять, какие значения могут быть получены в процессе работы программы, и писать тесты. Это идеал, на практике система типов не позволяет всегда достичь этого.

**Плохо:** `const val ROLE_ADMIN = "admin"; const val ROLE_USER = "user"`  
**Хорошо:** `enum class Role { Admin, User }`

**Плохо:** `class PaymentMethod(val isCard: Boolean, val cardNumber: String?, val iban: String?)`  
**Хорошо:**
```kotlin
sealed interface PaymentMethod {
    data class Card(val number: CardNumber) : PaymentMethod
    data class BankAccount(val iban: Iban) : PaymentMethod
}
```

### Неизбыточные данные
Структуры данных не должны быть избыточны.

**Плохо:** `class Answer(val hasAnswer: Boolean, val positiveAnswer: Boolean)`  
**Хорошо:** `enum class Answer { NoAnswer, No, Yes }`

Значение, которое может быть вычислено на основе других значений, не должно храниться.  
**Плохо:** `data class Account(val amount: Int, val amountIsPositive: Boolean)`  
**Хорошо:**
```kotlin
data class Account(val amount: Int) {
    val amountIsPositive: Boolean
        get() = amount > 0
}
```

### Сложность и комментарии
Сложный код - признак неправильной архитектуры. На практике обычно логика работы приложения простая. Если при этом появляется необходимость писать сложный код, это признак плохой архитектуры.

Лирическое отступление: в школе периодически попадались задачи, которые казались очень сложными, но иногда удавалось посмотреть на задачу с другой стороны и это позволяло существенно упростить решение. Яркий пример этого: при решении тригонометрической задачи удалось сильно её упростить, переведя координаты из декартовой системы в радиальную. Этот пример показывает, что иногда нужно взглянуть на функционал абстрактно и почувствовать его смысл, суть, идею, а не добавлять ещё один слой кода.

Комментарии и KDoc разрешены только для краткого описания причины принятия определённого решения, которое невозможно понять из кода. Язык программирования куда лучше естественного языка описывает логику.

### Мутабельность
Предпочтительный способ изменяемости - заменяемый снимок.  
**Плохо:** `val items = mutableListOf<Item>(); items.add(item)`  
**Хорошо:** `var items: List<Item> = emptyList(); items = items + item`

Нужно минимизировать количество изменяемых сущностей (var, MutableState, MutableStateFlow, MutableSharedFlow, ...). Если существует несколько одновременно изменяемых значений, нужно создать один неизменяемый класс, хранящий их снимки, и хранить уже его, заменяя атомарно.

### Идентификаторы
Идентификатор объекта - это не собственное свойство объекта, а его характеристика в контексте иерархии, в которой он находится.  
**Плохо:** `data class User(val id: UserId, val name: String)` в `List<User>`  
**Хорошо:** `data class User(val name: String)` в `Map<UserId, User>`

### Минимизируем глубину алгоритмической вложенности.

**Преждевременный выход:**  
**Плохо:** `if (user.isActive) { process(user) } else { return }`  
**Хорошо:** `if (!user.isActive) { return }; process(user)`

**Вынесение алгоритмической ветки в отдельную функцию:** `items.filter(::isValid)`

## Kotlin

### Ветвление
В when, перебирающем варианты значений, нельзя использовать else: все варианты нужно перечислить явно (Exhaustive when). Если несколько (пусть даже много) вариантов ведут к какому-то fallback результату, нужно их явно перечислить. else допустим только в when, не связанных с перебором значений. Это нужно для того, чтобы при добавлении нового варианта компилятор явно подсветил это и заставил обработать.

Использование as, as?, is (вне when) запрещено: это тоже неявный отказ от обработки всех возможных вариантов.

Выражения внутри веток if/else обязательно должны быть обёрнуты в фигурные скобки.

### Nullable и отсутствие значения
`?:` — только тривиальный fallback: `return`, литерал или простая константа.
`?.let` — только «преобразовать, если есть», без `else`.
Не полагаться на smart cast: после проверки явно присваивай значение или используй `?: return`.

**Хорошо:** `val title = userOrNull?.let(User::displayName)`
```kotlin
val name = nameOrNull ?: return
process(name)
```

### Ошибки
Нельзя бросать исключения. Ожидаемые ошибки — в типе результата (`Either`, `Option`, `Result`), а не в исключениях. Если тип ошибки не важен, а тип результата не nullable, можно вернуть null как признак ошибки.

### Sealed иерархии
Если все подтипы sealed интерфейса/класса переопределяют абстрактное поле родителя в своих конструкторах, то это поле должно быть вынесено за пределы sealed иерархии.

**Плохо:**
```kotlin
sealed interface Error { val argument: String }
data class Empty(override val argument: String) : Error
data class Incorrect(override val argument: String) : Error
```
**Хорошо:**
```kotlin
data class Error(
    val argument: String,
    val kind: Kind,
) {
    enum class Kind { Empty, Incorrect }
}
```

### Наследование
Не используем наследование вне sealed иерархий.

Вместо интерфейса пишется class с полями-лямбдами вместо абстрактных методов, вместо реализации интерфейса - создание класса.  
**Плохо:** `interface SettingsOpener { fun openSettings() }`  
**Хорошо:** `class SettingsOpener(private val openSettings: () -> Unit)`

Вместо наследования используется композиция.  
**Плохо:** `class Navigator : SettingsOpener`  
**Хорошо:** `class Navigator(private val settingsOpener: SettingsOpener)`

### Типизация и превратники
Примитивы/скаляры допустимы только внутри одной функции, все межсущностные взаимодействия должны быть типизированы.  
`@JvmInline value class UserId(val raw: String)`

Для сужения контекста и подготовки данных для передачи в функцию или конструктор удобно использовать функцию-превратник.
```kotlin
@JvmInline
value class UserId private constructor(val raw: String) {
    companion object {
        fun tryCreate(raw: String): UserId? = raw
            .takeIf(String::isNotEmpty)
            ?.let(::UserId)
    }
}
```

Если функция бизнес-логики простая, как и её функция-превратник, их можно объединить.
```kotlin
fun createUser(raw: String): User? = raw
    .takeIf(String::isNotBlank)
    ?.let(::User)
```

### Ссылки и ресиверы
Везде, где возможно, используем ссылки вместо замыканий.  
**Плохо:** `input.takeIf { it.isNotEmpty() }`  
**Хорошо:** `input.takeIf(String::isNotEmpty)`

Ресиверы в функциях-членах запрещены. Это усложняет вызов таких функций и понимание, кто тут this.

### Деструктуризация
Позиционная деструктуризация запрещена.

### Chain и форматирование
Минимизация глубины алгоритмической вложенности за счёт chain:  
**Плохо:** `Age(ageInput.toInt())`  
**Хорошо:**
```kotlin
ageInput
    .toInt()
    .let(::Age)
```

Не нужно хранить в поле то, что может возвращаться через getter.

Каждую chain-операцию пишем с новой строки.

Если количество параметров функции/конструктора больше 1-го, в определении и вызове каждый параметр пишется в отдельной строке. В вызове каждый аргумент передаётся именованно: `имяПараметра = значение`. Именованные аргументы и trailing comma обязательны.

## Arrow-KT

### Either и Option
Вместо бросания исключений (что запрещено) удобно использовать Either или Option (если тип результата nullable, а тип ошибки не важен).  
`fun tryParse(raw: String): Either<ParseError, Result>`

### Raise DSL
Для реализации сложных функций-превратников удобно использовать raise DSL.
```kotlin
either {
    val parsed = input
        .parse()
        .bind()
    parsed.name
}
```

Для собственных типов полезно создавать собственные raise DSL, если тип несёт больше семантики, чем `Option`/`Either`. Например, `Editable<T>` — это `Incorrect` или `Value(value, changed)`: в отличие от `Option`, он не только сообщает об отсутствии значения, но и отслеживает, изменилось ли хотя бы одно из полей. `editable { }` разворачивает `Editable` через `bind()` и собирает общий `changed`:

```kotlin
val user: Editable<User> = editable {
    val name = nameEditable.bind()
    ensure(name.isNotBlank())
    User(
        name = name,
        age = ageEditable.bind(),
    )
}
```

### Непустые коллекции
Вызов isEmpty/isNotEmpty на коллекции запрещён, нужно использовать toNonEmptyListOrNull()/toNonEmptySetOrNull().

## org.hnau.commons

Данные правила обязательны для org.hnau.* проектов (в них библиотеки org.hnau.commons.* уже подключены). org.hnau.commons.* тянут с собой Arrow-KT, так что и Arrow-KT правила тоже обязательны.

### Управление потоком
Для управления потоком выполнения можно использовать только if. else запрещён.

if удобно использовать для преждевременного выхода из блока (return/continue/break):  
`if (!user.notificationsAvailable) { return }`

when запрещён для управления потоком.

### Вычисление значения
Для вычисления значений в зависимости от условий используются chain-инструменты, из которых можно собирать длинные выражения.

Вместо if/else используется `org.hnau.commons.kotlin.foldBoolean`:
```kotlin
isChecked.foldBoolean(
    ifTrue = { 1f },
    ifFalse = { 0f },
)
```

Вместо ?/?: используется `org.hnau.commons.kotlin.foldNullable` или `org.hnau.commons.kotlin.ifNull`:
```kotlin
user.name.foldNullable(
    ifNull = { "Client" },
    ifNotNull = ::it,
)
```

Для перебора sealed подтипов используется fold-экстеншен (только внутри него допустим when по подтипам). Fold-экстеншен - это ручная обёртка над when, перебирающим подтипы.
```kotlin
orientation.fold(
    ifHorizontal = { 1f to 0f },
    ifVertical = { 0f to 1f },
)
```

when допустим только для обработки нескольких (> 2) исходов, не связанных с общим значением.
```kotlin
when {
    int < 10 -> Char('0'.code + int)
    else -> Char('A'.code + (int - 10))
}
```

### it
```kotlin
fold(
    ifIncorrect = { null },
    ifCorrect = ::it,
)
```

### Flow
Запрещено ручное перекладывание значений из одного Flow в другой в продуктовом коде (разрешено только в библиотечных функциях, которые как раз и обеспечивают преобразование Flow).

**Плохо:**
```kotlin
val state = initial.toMutableStateFlowAsInitial()
foo.collect { value -> state.value = value }
```

### StateFlow
Для выражения изменяемого, наблюдаемого состояния нужно использовать StateFlow (MutableStateFlow). Прямое чтение StateFlow.value разрешено только в ситуациях, когда важно именно текущее значение. Запрещено терять наблюдаемость.

### Преобразования StateFlow
Стандартные Flow-операции в Kotlin возвращают Flow (а не StateFlow), поэтому в `org.hnau.commons.kotlin.coroutines.flow.state.*` реализованы разнообразные экстеншены для StateFlow.

Если внутрь лямбды, передаваемой в StateFlow-экстеншен, передаётся параметр CoroutineScope, его нужно называть так же, как называется CoroutineScope, передаваемый в сам экстеншен. Такое перекрытие имени делается намеренно - для защиты от утечек CoroutineScope.
```kotlin
amount.mapWithScope(scope = scope) { scope, amount ->
    AmountNotifier(
        scope = scope,
        amount = amount,
    )
}
```

Для многих операций есть три варианта с общей идеей: основной создаёт собственный MutableStateFlow и подписку в переданном scope, WithScope дополнительно передаёт в лямбду CoroutineScope, привязанный к времени жизни текущего значения, а Lite не создаёт новый MutableStateFlow и годится для лёгких лямбд, которые могут вызываться несколько раз на одно значение.

**mapState.** Преобразует текущее значение StateFlow в другое значение, сохраняя наблюдаемость результата.
`val visible = amount.mapState(scope = scope) { amount -> amount.isPositive }`
- mapWithScope — WithScope-вариант
- mapStateLite — Lite-вариант

**flatMapState.** Преобразует каждое значение StateFlow в новый StateFlow; при изменении входного значения подписка на предыдущий StateFlow отменяется.
`val amount = state.flatMapState(scope = scope) { state -> state.amountState }`
- flatMapWithScope — WithScope-вариант
- flatMapStateLite — Lite-вариант

**derivedStateFlowOf.** Та же идея, что и derivedStateOf из Compose. Внутри derivedStateFlowOf у StateFlow появляется state-экстеншен, который не только возвращает текущее значение, но и подписывается на обновления, которые приводят к перезапуску лямбды, передаваемой в derivedStateFlowOf.
```kotlin
val amount = derivedStateFlowOf(scope = scope) {
    userOrNull.state?.amount?.state
}
```
То же можно сделать и через flatMapState, но будет многословнее, хотя и производительнее.

**combineState.** Объединяет два StateFlow в один с помощью combine; обновления собираются в переданном scope.
```kotlin
combineState(
    scope = scope,
    first = name,
    second = surname,
) { name, surname ->
    User(
        name = name,
        surname = surname,
    )
}
```
- combineStateWith — вариант в виде экстеншена на первый StateFlow
- combineStateLite — Lite-вариант

**mapReusable.** Преобразует значение StateFlow с переиспользованием результатов по ключу: buildState вызывается только для новых ключей, а scope исчезнувших ключей отменяется.
```kotlin
users.mapListReusable(
    scope = scope,
    extractKey = KeyValue<UserId, *>::key,
    transform = { scope, user ->
        UserProcessor(
            scope = scope,
            user = user,
        )
    },
)
```
- mapListReusable — преобразует StateFlow<List<I>> в StateFlow<List<O>>, переиспользуя результаты transform по ключу extractKey
- mapNonEmptyListReusable — то же для StateFlow<NonEmptyList<I>> и StateFlow<NonEmptyList<O>>
- mapZipListReusable — то же для StateFlow<ZipList<I>> и StateFlow<ZipList<O>>

**stick.** Преобразует StateFlow<I> в StateFlow<R> с помощью Stickable: пока tryUpdateValue возвращает true, текущий Stickable и его scope сохраняются, иначе предыдущий scope отменяется и создаётся новый Stickable.
```kotlin
amountOrNull
    .stickNotNull(scope = scope)
    .mapWithScope(scope = scope) { scope, amountOrNull ->
        amountOrNull?.let { amount ->
            AmountNotifier(
                scope = scope,
                amount = amount,
            )
        }
    }
```
- stickNotNull — преобразует StateFlow<T?> в StateFlow<StateFlow<T>?> с сохранением актуального не-null значения и сбросом при null

**toMutableStateFlowAsInitial.** Создаёт MutableStateFlow с данным значением в качестве начального. Нужно использовать этот экстеншен вместо явного создания MutableStateFlow.
```kotlin
userOrNull.flatMapWithScope(scope = scope) { scope, userOrNull ->
    userOrNull.foldNullable(
        ifNull = { 0.toMutableStateFlowAsInitial() },
        ifNotNull = User::amount,
    )
}
```
