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

Использование as, as?, is (вне when), filterIsInstance для sealed подтипов запрещено: это тоже неявный отказ от обработки всех возможных вариантов.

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

### Плагины и Gradle-инфраструктура

В проектах `org.hnau.*` почти вся Gradle-обвязка настраивается автоматически плагинами `org.hnau.plugin.*`. В `build.gradle.kts` модуля обычно указывается только набор hnau-плагинов и зависимости, специфичные именно для модуля. Не нужно вручную прописывать `include`, `repositories`, базовые Kotlin/Android/Compose-плагины, версии стандартных библиотек, `compilerOptions`, JVM target и KSP-зависимости генераторов.

**`settings.gradle.kts`.** Подключается settings-плагин:
```kotlin
pluginManagement {
    repositories {
        mavenLocal()
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}

plugins {
    id("org.hnau.plugin.settings") version "1.34.9"
}
```
Он сам:
- настраивает репозитории (`google()`, `mavenCentral()`, `mavenLocal()`);
- создаёт version catalog `hnau` с алиасами плагинов (`hnau.plugins.*`, в том числе `hnau.plugins.ksp`, `hnau.plugins.kotlin.serialization`, `hnau.plugins.hnau.*`) и стандартных библиотек (`hnau.commons.*`, `hnau.kotlinx.*`, `hnau.ktor.*`, `hnau.kotlinpoet.*`, `hnau.ksp.api`, `hnau.kermit` и т.п.);
- рекурсивно находит все каталоги с `build.gradle.kts` и включает их в проект — `include(...)` для модулей писать не нужно;
- поддерживает общий блок `hnau { publish { ... } }` в `settings.gradle.kts` для параметров публикации, которые применяются ко всем библиотечным модулям.

Собственные внешние зависимости, которых нет в `hnau`-каталоге, можно по-прежнему объявлять в `gradle/libs.versions.toml` и подключать через `libs.*`. Дублировать в нём стандартные библиотеки и версии плагинов не нужно.

**Плагины модуля.** В `plugins {}` подключаются алиасы из каталога `hnau.plugins.*` без версии. Один из hnau-плагинов выбирает тип модуля и сам применяет нужный Kotlin/Android/Compose-плагин и его настройки:

- `hnau.plugins.hnau.jvm` — JVM-библиотека (Kotlin JVM, JVM 17). Для запускаемого JVM-приложения дополнительно подключается стандартный `application`.
- `hnau.plugins.hnau.jvmAndroidApp` — Android-приложение (сам применяет Android application, Kotlin Compose и Android/Compose-зависимости; настраивает версию по `version.properties`).
- `hnau.plugins.hnau.kmp` — чистый KMP-модуль (Kotlin Multiplatform; таргеты JVM, `linuxX64`, `wasmJs`).
- `hnau.plugins.hnau.kmpAndroid` — KMP-библиотека с Android-таргетом (применяет Android Multiplatform Library, настраивает namespace, `compileSdk`, `minSdk` и Android-зависимости).
- `hnau.plugins.hnau.kmpAndroidWithCompose` — KMP + Android + Compose Multiplatform (применяет Compose и Kotlin Compose compiler, настраивает desktop-таргет, Compose-зависимости и stability config).
- `hnau.plugins.hnau.plugins` — модуль Gradle-плагина (`kotlin-jvm` + `java-gradle-plugin`, Gradle API и библиотеки для разработки плагинов).

`hnau.plugins.ksp` и `hnau.plugins.kotlin.serialization` подключаются дополнительно, только если модулю действительно нужны KSP-генерация или `kotlinx.serialization`.

**Что настраивается само.**
- Автоматически применяется базовый Kotlin-плагин выбранного типа модуля (JVM/KMP) и нужные Android/Compose-плагины.
- Добавляются базовые зависимости: `commons-kotlin`, Arrow (`core`, `core-serialization`, `fx-coroutines`, `optics`), `kotlinx-coroutines-core`, `kotlinx-datetime`, Kermit, BigNum, `kotlin-test` в тесты. Если подключён `hnau.plugins.kotlin.serialization`, сам добавляется `kotlinx-serialization-core`.
- Задаются JVM target 17, opt-in для `ExperimentalTime`, `ExperimentalUuidApi`, `ExperimentalContracts`, `ExperimentalSerializationApi`, флаг `-Xcontext-parameters`, JUnit Platform для тестов.
- Для KMP-модулей `commonMain`-генерация KSP и каталог `build/generated/ksp/metadata/commonMain/kotlin` подключаются автоматически, а задачи остальных таргетов/Dokka зависят от `kspCommonMainKotlinMetadata`.
- При наличии `hnau { publish { ... } }` библиотечные модули автоматически получают публикацию (Maven Central, подпись, Dokka, координаты из имени проекта и пути модуля). Приложение и модули из `exclude` от публикации отключаются автоматически — `maven-publish` вручную настраивать не нужно.

**KSP и кодогенераторы `/gen`.** Если в модуле подключён `hnau.plugins.ksp`, hnau-плагин сам:
- добавляет в зависимости аннотации всех генераторов (`commons-gen-{pipe,loggable,sealup,enumvalues,fold}-annotations`);
- подключает все процессоры (`commons-gen-{pipe,loggable,sealup,enumvalues,fold}-processor`) в KSP-конфигурацию (`ksp` для JVM, `kspCommonMainMetadata` для KMP);
- подключает Arrow optics processor.

Поэтому для использования `@Fold`, `@EnumValues`, `@Pipe`, `@SealUp`, `@Loggable` достаточно применить плагин `hnau.plugins.ksp` — не нужно добавлять в `build.gradle.kts` зависимости `ksp("org.hnau.commons:commons-gen-...")` и `implementation("org.hnau.commons:commons-gen-...-annotations")`. Без KSP-плагина процессоры (включая Arrow optics) не подключаются. В самом репозитории `commons` собственные генераторы для модулей `commons` пропускаются, чтобы не создавать цикл зависимостей; в проектах-потребителях они подключаются всегда.

**Типичный KMP-модуль:**
```kotlin
plugins {
    id(hnau.plugins.kotlin.serialization.get().pluginId)
    id(hnau.plugins.ksp.get().pluginId)
    id(hnau.plugins.hnau.kmpAndroid.get().pluginId)
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                api(hnau.commons.app.model)
                api(project(":data"))
                implementation(hnau.kotlinx.serialization.json)
            }
        }
    }
}
```

**Типичный JVM-модуль:**
```kotlin
plugins {
    application
    id(hnau.plugins.ksp.get().pluginId)
    id(hnau.plugins.hnau.jvm.get().pluginId)
}

application {
    mainClass = "org.hnau.example.app.MainKt"
}

dependencies {
    implementation(hnau.ktor.server.core)
    implementation(project(":dto"))
}
```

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

## Кодогенераторы `/gen`

Генераторы подключаются через KSP. Аннотации лежат в `org.hnau.commons.gen.<генератор>.annotations`. Сгенерированные файлы находятся в `build/generated/ksp` и не редактируются вручную: изменяется исходная декларация или аннотация.

### @Fold

**Когда.** Для ветвления по `enum`, `sealed class` или `sealed interface` и для получения метаданных о вариантах. В `org.hnau.*` вместо ручного `when` по подтипам используется `fold`, поэтому `@Fold` заменяет ручной fold-экстеншен и гарантирует, что при добавлении варианта компилятор потребует обработать его.

**Что генерируется.** В том же пакете файл `<Имя>_Fold.kt`:
- `fold(...)` — лямбда на каждый вариант;
- `foldRaw(...)` — лямбда, принимающая вариант целиком;
- опционально `ordinal`, `name` и `nonEmptyEntries`.

Поведение `fold`:
- `enum` — лямбда на каждый entry без аргументов; `foldRaw` передаёт сам entry;
- `sealed` `data object`/`object` — без аргументов;
- `sealed` `data class` — деструктуризация публичных свойств primary-конструктора: `ifVariant = { first, second -> ... }`;
- `sealed class` без `data` — одним аргументом передаётся сам вариант.

Обычно используется `fold`. `foldRaw` нужен, когда требуется сам объект варианта, например для реализации обёрток поверх сгенерированного типа. Для generic sealed-типов параметры типа сохраняются в сгенерированных функциях.

**Опции.**
- `nonEmptyEntries = true` — только для `enum`, требует `companion object`. Генерирует кэшированное свойство `Enum.nonEmptyEntries: NonEmptyList<Enum>`. Используется вместо повторного `entries.toNonEmptyListOrThrow()` и когда по правилам нужен непустой список вариантов.
- `ordinal = true` — только для `sealed` (`enum` уже имеет `ordinal`). Генерирует `val Type.ordinal: Int`, равный позиции варианта в объявлении. Удобно для стабильного ключа (`StateContent(contentKey = State::ordinal)`, ключи стеков, сравнение). Порядок вариантов после этого является частью контракта: переставлять их нельзя, если `ordinal` уже используется как ключ или сохраняется.
- `name = true` — только для `sealed` (`enum` уже имеет `name`). Генерирует `val Type.name: String` с именем варианта. Нужен, когда требуется строковый идентификатор варианта.

```kotlin
@Fold(
    nonEmptyEntries = true,
)
@EnumValues
@Serializable
enum class TransactionType {
    Entry,
    Transfer,
    ;

    companion object
}

@Fold(
    ordinal = true,
)
sealed interface State {
    data object Waiting : State
    data class Error(val message: String) : State
}

val text = state.fold(
    ifWaiting = { "Waiting" },
    ifError = { message -> message },
)
```

### @EnumValues

**Когда.** Нужно сопоставить каждому значению `enum` значение некоторого типа `T`: состояния вкладок, проекторы, сообщения, префиксы, колонки, результаты расчёта по направлениям. `XxxValues<T>` типобезопасно заменяет `Map<Enum, T>` и ручной `when`/`get`: при добавлении нового entry компилятор потребует заполнить его во всех местах создания контейнера.

**Что генерируется.** В том же пакете класс `XxxValues<out T>` (имя меняется через `valuesClassName`):
- свойство на каждый entry; имя — имя entry с маленькой первой буквой (`AnalyticsTab.Accounts` → `accounts`);
- `operator fun get(enum): T` — доступ по entry;
- `map(transform)` — преобразование всех значений, в том числе с передачей entry в лямбду;
- `combineWith(other, combine)` — попарное объединение двух контейнеров;
- `companion object { create(createValue: (Enum) -> T): XxxValues<T> }` — создание из функции;
- `copy(enum, transform)` — иммутабельная замена одного значения.

Видимость контейнера соответствует видимости `enum`. `serializable = true` добавляет `@Serializable` к контейнеру — нужно, если он хранится в сериализуемом `Skeleton`/состоянии.

```kotlin
val tabs: AnalyticsTabValues<AnalyticsTabProjector> = AnalyticsTabValues(
    accounts = accountsProjector,
    graph = graphProjector,
)

val selected = tabs[selectedTab]
val updated = tabs.copy(selectedTab) { projector -> createProjector(projector) }

val byDirection = AmountDirectionValues.create { direction ->
    valuesByDirection[direction]
}
```

### @Pipe

**Когда.** Для интерфейсов зависимостей компонентов (Model, Projector и т.п.), чтобы не писать реализации зависимостей и не протаскивать вручную общие зависимости через всю иерархию.

**Как работает.** Интерфейс должен быть `interface` без параметров типа:
- свойства (`val`) — зависимости текущего уровня;
- функции — фабрики зависимостей дочерних компонентов, возвращающие их тип зависимостей.

Генератор находит реализации дочерних `@Pipe`-интерфейсов и сам собирает их конструкторы. Требуемая зависимость ищется по типу среди параметров фабричного метода и свойств родительского интерфейса; если её нигде нет, она поднимается в приватное поле родительской реализации и так до корня. Из-за сопоставления по типу два свойства (или два параметра одного фабричного метода) не могут иметь одинаковый тип — для этого используются отдельные типы/value class. Non-null зависимость может удовлетворить nullable-требование.

**Режимы.**
- `@Pipe` — базовый режим для промежуточных уровней. Генерирует реализацию `XxxDependenciesImpl`, которую используют родительские сгенерированные реализации. Вручную её создавать не нужно.
- `@Pipe(fromArguments = true)` + `companion object` — дополнительно генерирует `Dependencies.Companion.impl(...)` (или свойство `impl` без аргументов). Используется для явного создания зависимостей на входе приложения, в тестах и на границах компонентов, где зависимости собираются из известных аргументов.
- `@Pipe(fromInputs = true)` — генерирует публичный `XxxDependenciesInputs` со всеми зависимостями (включая поднятые из дочерних компонентов) и `toXxxDependencies()`. Используется для корневых компонентов: `Dependencies` может оставаться `internal`, а внешний код (composition root) передаёт `Inputs` в конструктор. Companion не нужен; все типы входов должны быть публичными.

`Dependencies.impl(...)`/`Inputs` создаются только в composition root или тестах. Дочерние зависимости всегда создаются через `dependencies.child(...)`.

```kotlin
class AmountModel(
    private val scope: CoroutineScope,
    private val skeleton: Skeleton,
    dependencies: Dependencies,
) {

    @Pipe
    interface Dependencies {
        val budgetRepository: BudgetRepository
    }
}

class RootModel(
    scope: CoroutineScope,
    inputs: RootModelDependenciesInputs,
    skeleton: Skeleton,
) {

    private val dependencies: Dependencies = inputs.toRootModelDependencies()

    @Pipe(fromInputs = true)
    internal interface Dependencies {
        fun loadBudgets(): LoadBudgetsModel.Dependencies
    }
}

@Pipe(fromArguments = true)
interface Dependencies {
    val dbAccessor: DBAccessor

    companion object
}

val dependencies = Foo.Dependencies.impl(dbAccessor = dbAccessor)
```

### @SealUp

**Когда.** Есть открытый интерфейс и фиксированный набор внешних классов, которые его реализуют, а нужно получить закрытую sealed-иерархию: состояния экранов/стеков, моделей, проекторов, скелетонов. В отличие от `@Fold`, где варианты уже объявлены подтипами `sealed`-иерархии, `@SealUp` сам создаёт sealed-интерфейс, обёртки над классами-вариантами, делегирование и фабрики.

**Что генерируется.** В том же пакете:
- `sealed interface <sealedInterfaceName> : <ИсходныйИнтерфейс>`; при `ordinal = true` дополнительно `Comparable` и свойство `ordinal`;
- вложенные `data class`-обёртки с полем `wrappedValuePropertyName` для переданного типа и `data object` для вариантов `Unit::class`/`Nothing::class`;
- обёртки реализуют члены исходного интерфейса делегированием к обёрнутому значению (сохраняются `@Composable`, аннотации, видимость, mutability);
- `fold(...)` по сгенерированным вариантам (по умолчанию);
- фабрики на `Companion` исходного интерфейса (по умолчанию): `<variant>(value)` и перегрузки для публичных конструкторов обёрнутого класса, включая варианты с default-аргументами;
- при `serializable = true` — `@Serializable` на sealed-интерфейсе и обёртках и `@SerialName(serialName)` у вариантов.

**Опции.**
- `variants = [Variant(type = X::class, identifier = "x"), ...]` — обязательный список вариантов. `identifier` по умолчанию — относительное имя класса с маленькой первой буквой (`wrapperClassName` — капитализированный `identifier`, `serialName` — `identifier`). Для стабильного сериализованного/внешнего контракта `identifier`/`serialName` лучше задавать явно.
- `wrappedValuePropertyName` — имя поля обёртки, по умолчанию — имя интерфейса с маленькой буквы; обычно задаётся `"model"`, `"projector"`, `"skeleton"`.
- `sealedInterfaceName` — имя сгенерированного sealed-интерфейса. По умолчанию для вложенного интерфейса склеивается путь (`OuterInner`), для верхнеуровневого добавляется суффикс `Sealed`. Обычно задаётся явно.
- `ordinal = true` (по умолчанию) — генерирует `ordinal` и `Comparable`; порядок в `variants` задаёт ordinal и является частью контракта при использовании как ключа/порядка. Можно отключить, если упорядочивание не нужно.
- `serializable = true` — для иерархий, попадающих в `Skeleton`/сериализуемое состояние; обёрнутые значения тоже должны быть сериализуемыми.
- `fold = true` (по умолчанию) — генерировать fold-экстеншен.
- `factoryMethods = true` (по умолчанию) — генерировать фабрики на `Companion`; для этого у исходного интерфейса должен быть `companion object`. `false` позволяет обойтись без companion.

Вариант без полезной нагрузки объявляется как `Variant(type = Unit::class, identifier = "categories")` (или `Nothing::class`) и превращается в `data object`. Такой вариант нечего делегировать, поэтому у исходного интерфейса не должно быть свойств/методов (только `companion object`).

`fold` передаёт в лямбду обёрнутое значение для классовых вариантов и не принимает аргументов для `Unit`/`Nothing`-вариантов и вариантов-объектов.

```kotlin
@SealUp(
    variants = [
        Variant(type = LLMConnectionProjector.Tab::class),
        Variant(type = MainCircleUserPromptProjector.Tab::class),
    ],
)
interface Tab {

    val isSuccess: StateFlow<Boolean>

    @Composable
    fun Content()

    companion object
}

// Использование:
val tab: SettingsMainProjectorTab = Tab.llmConnectionProjectorTab(
    LLMConnectionProjector.Tab(
        model = model,
        dependencies = dependencies,
    ),
)
val isSuccess = tab.fold(
    ifLlmConnectionProjectorTab = { tab -> tab.isSuccess },
    ifMainCircleUserPromptProjectorTab = { tab -> tab.isSuccess },
)

@SealUp(
    variants = [
        Variant(
            type = BudgetModel.Skeleton::class,
            identifier = "budget",
        ),
        Variant(
            type = Unit::class,
            identifier = "categories",
        ),
    ],
    wrappedValuePropertyName = "skeleton",
    serializable = true,
)
interface ElementSkeleton {
    companion object
}
```

Остальные параметры `@SealUp` и `Variant` нужны только для переопределения значений по умолчанию: например, `serializable = true` для `Skeleton`, явные `identifier`/`serialName` для стабильного контракта сериализации или `wrappedValuePropertyName = "projector"`, если стандартное имя свойства обёртки не подходит.

Для `serializable = true` сериализуемые варианты должны иметь `@Serializable`, а `serialName` варианта задаёт имя дискриминатора в JSON/CBOR.

### @Loggable

**Когда.** Классу нужен Kermit-логгер. Генератор создаёт расширение `logger: co.touchlab.kermit.Logger` с ленивой инициализацией (`Logger.withTag(tag)`) — не нужно вручную заводить поле логгера и дублировать тег.

**Что генерируется.** В том же пакете файл `<ИмяКласса>Logger.kt`:
- если у класса есть `companion object` — `val Class.Companion.logger`, доступное внутри класса как `logger`;
- если companion нет — `val Class.logger` на экземпляре (`instance.logger`).

`tag` по умолчанию — простые имена класса вместе с вложенностью без пакета (`AsyncRegistry`, `OuterInner`). Можно задать явно: `@Loggable(tag = "MyTag")`. Аннотация применима только к классам с видимостью `public`/`internal`.

```kotlin
@Loggable
internal class AsyncRegistry(...) {

    fun fail(error: Throwable) {
        logger.e(error) { "Async failed" }
    }
}
```
