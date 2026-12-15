# Aether UI

**Fabric · Minecraft 26.3 и 26.4 · Java 25 · MIT**

[Скачать 3.0.0](https://github.com/Woralem/AetherUI/releases/tag/v3.0.0) · [Галерея](#галерея) · [Подключение](#подключение) · [Первое окно](#первое-окно) · [Сборки и тесты](https://github.com/Woralem/AetherUI/actions/workflows/build.yml)

Aether UI — клиентская Java-библиотека для создания меню поверх Minecraft. Вы описываете компоненты и их состояние, а Aether рассчитывает раскладку, обрабатывает ввод и рисует интерфейс на GPU. Шрифт Inter, скругления, тени и размытие фона можно сочетать с моделями предметов и портретом игрока.

[![Aether Gallery в Minecraft 26.4. Кольцевая диаграмма, вкладки и боковая панель поверх размытого фона](.github/preview/gallery.png)](.github/preview/gallery.png)

## Быстрый старт

| Задача | Что скачать |
| --- | --- |
| Попробовать меню и демо | [Комплект 26.3](https://github.com/Woralem/AetherUI/releases/download/v3.0.0/AetherUI-3.0.0-MC26.3-Windows-x64.zip) или [комплект 26.4](https://github.com/Woralem/AetherUI/releases/download/v3.0.0/AetherUI-3.0.0-MC26.4-Windows-x64.zip) |
| Подключить к своему моду | [SDK 3.0.0 с примером, документацией и Maven](https://github.com/Woralem/AetherUI/releases/download/v3.0.0/AetherUI-3.0.0-SDK.zip) |
| Установить только ядро | [JAR 26.3](https://github.com/Woralem/AetherUI/releases/download/v3.0.0/aether-ui-3.0.0.jar) или [JAR 26.4](https://github.com/Woralem/AetherUI/releases/download/v3.0.0/aether-ui-3.0.0%2Bmc26.4.jar) |

[Установите демомод](docs/INSTALL.md) и нажмите **K → Studio → Компоненты**. На вкладке «Обзор» переключите вид диаграммы и попробуйте отключить «Стекло», чтобы сравнить фон. Дополнительный плеер нужен только для YouTube.

## Галерея

Снимки сделаны в Minecraft 26.3 и 26.4 с Aether UI 3.0. Нажмите на снимок, чтобы рассмотреть детали.

| [История цен](docs/MARKET.md) | [Инвентарь](docs/MINECRAFT.md) |
| --- | --- |
| [![Незеритовый слиток, цены в алмазах и подсказка с медианой и минимумом](.github/preview/market.png)](.github/preview/market.png) | [![Портрет игрока и восемь слитков после переноса в ячейку 24](.github/preview/inventory.png)](.github/preview/inventory.png) |
| Откройте **Studio → Цены**. Нажмите на график, чтобы закрепить точку. Цены и лоты взяты из локального примера. | В мире откройте **Studio → Ещё → Инвентарь**. Перетащите стопку между слотами. Меняется только копия инвентаря. |

| [Aether Studio](docs/INSPECTOR.md) | [Aether Lab](docs/LAB.md) |
| --- | --- |
| [![Редактор панели звука с палитрой, отступами и предпросмотром](.github/preview/studio.png)](.github/preview/studio.png) | [![Кривая пружинной анимации, тема Lagoon и график профилировщика](.github/preview/lab.png)](.github/preview/lab.png) |
| Измените заголовок и палитру панели звука. Нажмите «Копировать Java», чтобы получить исходный код окна. Клавиша **F8** откроет дерево компонентов. | В **Aether Lab** выберите тему, сравните режимы размытия и откройте «По узлам», чтобы увидеть затраты отдельных компонентов. |

<details>
<summary><strong>Цвет, тени, SVG и Markdown</strong></summary>

| Цвет и тени | Текст и фото |
| --- | --- |
| [![Палитра HEX, RGB, HSV и прозрачности с предпросмотром цветной тени](.github/preview/color.png)](.github/preview/color.png) | [![Векторный пейзаж и прокручиваемый документ Markdown с цитатой и кодом](.github/preview/svg.png)](.github/preview/svg.png) |

Откройте **Компоненты → Цвет и тени**, введите HEX-код и настройте рассеивание и смещение тени. В разделе **Текст и фото** увеличьте SVG колёсиком, переместите рисунок мышью и нажмите **Home**, чтобы вернуть исходный масштаб.

[Код галереи](src/demo/java/dev/aetherui/client/screen/GalleryScreen.java) · [Графический API](docs/GRAPHICS.md)

</details>

<details>
<summary><strong>Поиск, перетаскивание и контекстное меню</strong></summary>

| Поиск по списку | Перенос между компонентами |
| --- | --- |
| [![Открытый список шрифтов с фильтром по введённой букве](.github/preview/select.png)](.github/preview/select.png) | [![Уведомление о переносе и меню с действиями «Очистить» и «Помощь»](.github/preview/context.png)](.github/preview/context.png) |

Откройте **Компоненты → Ввод и выбор**. Начните вводить название шрифта и нажмите **Enter**. Перетащите текст с левой кнопки на правую, затем нажмите на неё правой кнопкой мыши.

[Примеры обработчиков событий](docs/WIDGETS.md)

</details>

<details>
<summary><strong>Форма из JSON и таблица на миллион строк</strong></summary>

| [Форма настроек](docs/FORMS.md) | [Данные и GIF](docs/DATA.md) |
| --- | --- |
| [![Поля профиля, масштаба, подписей и звука в сетке из двух колонок](.github/preview/form.png)](.github/preview/form.png) | [![Виртуальная таблица с миллионом строк и график цены выбранной записи](.github/preview/data.png)](.github/preview/data.png) |

Оба примера находятся в **Studio → Ещё**. В форме нажмите **JSON**, измените подпись в `config/aether-form.json` и сохраните файл. В таблице выберите строку и нажмите **End**, чтобы перейти к последней записи. График обновляется вместе с выбором.

</details>

<details>
<summary><strong>Адаптивная раскладка и смена темы</strong></summary>

| Широкое окно · Graphite | Узкое окно · Lagoon |
| --- | --- |
| [![Кнопки счётчика стоят в ряд, выбрана тема Graphite](.github/preview/wide.png)](.github/preview/wide.png) | [![Кнопки в колонке, фокус на переключателе Lagoon, значение счётчика сохранено](.github/preview/narrow.png)](.github/preview/narrow.png) |

В [примере на 26 строк](example/src/main/java/example/Counter.java) вызов `.stackBelow(400)` перестраивает кнопки в колонку, когда им не хватает места. Смена темы и размера окна сохраняет значение счётчика.

</details>

## Документация

- Начните с [перехода на 3.0](docs/MIGRATION.md), [интерактивного справочника](site/index.html) в распакованном SDK или [готового мода](example/src/main/java/example/CounterClient.java).
- Изучите [компоненты и события](docs/COMPONENTS.md), [примеры виджетов](docs/WIDGETS.md), [шейдеры и кэш](docs/GRAPHICS.md), [низкоуровневый API и Java2D](docs/API.md).
- Для замеров OpenGL и Vulkan используйте [тестовый сценарий](docs/GPU-TEST.md), [локальный просмотрщик CSV](site/gpu.html) и [результаты замеров](docs/PERFORMANCE.md).
- [История выпусков](CHANGELOG.md) · [Текущий статус](docs/STATUS.md) · [План](ROADMAP.md) · [Журнал](docs/DEVELOPMENT.md) · [Архитектурные решения](docs/DECISIONS.md) · [Как внести вклад](CONTRIBUTING.md)

## Подключение

Нужны Java 25, Fabric Loader 0.20.1 и подходящий для вашей версии Minecraft Fabric Loom. Используйте одну строку таблицы. У 26.4 другой API текстур, поэтому поставляются две сборки.

| Minecraft | Зависимость Maven | Файл в папке mods |
| --- | --- | --- |
| 26.3 | `dev.aetherui:aether-ui:3.0.0` | `aether-ui-3.0.0.jar` |
| 26.4 | `dev.aetherui:aether-ui:3.0.0+mc26.4` | `aether-ui-3.0.0+mc26.4.jar` |

Скопируйте папку `repo` из SDK рядом с вашим `build.gradle`. Там находятся оба артефакта с POM, метаданными Gradle и исходниками. Внешняя публикация не требуется.

```groovy
repositories {
    maven {
        url = uri('repo')
        content { includeGroup 'dev.aetherui' }
    }
}
dependencies {
    implementation 'dev.aetherui:aether-ui:3.0.0'
}
```

Либо поместите подходящий JAR в папку `libs` и используйте `implementation files('libs/aether-ui-3.0.0.jar')` для 26.3. В проекте с раздельными наборами исходников используйте `clientImplementation`. В объект `depends` вашего `fabric.mod.json` добавьте `"aether-ui": "^3.0.0"`. Для установки игроку понадобится JAR ядра в папке `mods`. Размещайте UI только в клиентском коде.

## Первое окно

```java
import dev.aetherui.client.ui.*;
import static dev.aetherui.client.ui.Ui.*;
import net.minecraft.client.gui.screens.Screen;

public final class Counter extends UiScreen {
    public Counter(Screen parent) {
        super("Счётчик", 400, 220, parent);
        var count = State.of(0);
        content(column(
            label("Счётчик").font(18, true, 0xffb7c5ff),
            label(() -> "Нажатий  " + count.get()).font(26, true, 0xffffffff).grow(1),
            button("Добавить", () -> count.set(count.get() + 1)).primary()
        ).padding(24).gap(12).gradient(0xff282441, 0xff151524, 22));
    }
}
```

В обработчике клиентского события вызовите `client.gui.setScreen(new Counter(client.gui.screen()))`. Окно можно двигать, изменять в размере и закрывать по Esc. Изменение `count` обновляет команды зависимой подписи. Атлас шрифта включён в JAR, а скругления вычисляет шейдер. Во время работы такого окна Java2D не вызывается.

## Модули

| Часть проекта | Содержимое |
| --- | --- |
| `src/main` | Ядро, компоненты, ввод, графика, UiCanvas, потоки RGBA. Нет своей точки входа, клавиш, сети и зависимости от Fabric API. |
| `src/atlas` | Готовые страницы Inter MTSDF и метрики с кернингом. Gradle упаковывает их без внешних инструментов. |
| `src/mc26.3`, `src/mc26.4` | Версионные адаптеры экранов и вывода |
| `src/demo` | Prism Drop, Studio, Aether Lab, рынок, галерея, медиапанель, HUD и автономный источник кадров. Для запуска нужен Fabric API. |
| `media` | Дополнительный плеер Windows x64 с WebView2 |
| `example` | Отдельный Fabric-проект, подключающий библиотеку через Maven |

## Сборка из исходников

Нужен JDK 25 с модулем `java.desktop`. Для первой сборки потребуется сеть. В Windows запускайте команды из корня SDK. На Linux и macOS используйте `sh ./gradlew`. Для 26.4 добавляйте аргумент `"-Pmc=26.4"`. Без него собирается 26.3.

| Команда | Результат |
| --- | --- |
| `.\gradlew.bat build` | Тесты, ядро, исходники и демо в `build/libs` |
| `.\gradlew.bat build "-Pmc=26.4"` | Та же сборка в `build/mc26.4/libs` |
| `.\gradlew.bat runClient` | Открывает клиент с демо в профиле разработки |
| `.\gradlew.bat publishUiPublicationToBundleRepository` | Репозиторий текущей сборки в `build/repo` или `build/mc26.4/repo` |
| `.\gradlew.bat -p example build` | Сборка внешнего мода из локального репозитория сборки или готового `repo` SDK |
| `.\gradlew.bat -p example runClient` | Клиент с примером счётчика, нажмите K на главном экране |
| `.\gradlew.bat publishToMavenLocal` | Установка ядра в локальный Maven текущего пользователя |
| `.\gradlew.bat mediaWindows` | Плеер для Windows x64 |
| `.\gradlew.bat installMediaDev` | Сборка и копирование плеера в `run/aether-media` либо в `run/26.4/aether-media` |

Команда `clean` для 26.3 очищает общий каталог `build`, включая результаты 26.4. При подготовке обеих версий сначала выполните очистку и сборку 26.3, затем собирайте 26.4. Запускайте задачи разных версий последовательно, у них общий каталог проекта и кэш Gradle.

Для сборки плеера нужны Windows x64 и компилятор .NET Framework в каталоге Framework64. Задача загружает Microsoft.Web.WebView2 1.0.4402.50 из NuGet и проверяет SHA-256 пакета. Для воспроизведения нужен установленный WebView2 Runtime.

## Локальный чекпоинт

На Windows из корня проекта соберите сначала `build mediaWindows publishUiPublicationToBundleRepository`, затем `build publishUiPublicationToBundleRepository "-Pmc=26.4"` с помощью gradlew.bat. Соберите пример для обоих клиентов. В PowerShell выполните `& .\tools\checkpoint.ps1 -Version 3.0.0 -Note 'Описание изменений'`. В Windows PowerShell 5.1 для корректного чтения UTF-8 без BOM можно воспользоваться `& ([scriptblock]::Create([IO.File]::ReadAllText((Resolve-Path 'tools/checkpoint.ps1')))) '3.0.0' 'Описание изменений'`.

Скрипт проверяет отчёты JUnit, JAR и версии, файлы атласа и отсутствие игровых ресурсов в JAR, распаковывает архивы для проверки, формирует SHA256SUMS.txt и READY.txt в `dist/3.0.0`. Готовая версия защищена от повторной упаковки. Рабочие копии остаются в .local. Для публикации в общий доступ выберите только подготовленные файлы из dist. Сам скрипт ничего не публикует.

## Лицензии

Сводный список доступен в [уведомлениях о сторонних компонентах](THIRD_PARTY_NOTICES.md).

Код Aether UI, демо, пример и исходники плеера распространяются по [MIT](LICENSE). Шрифты Inter и данные их атласа имеют [SIL OFL 1.1](src/main/resources/assets/aether-ui/fonts/OFL.txt). Gradle Wrapper и Fabric API распространяются по Apache 2.0. В бинарной поставке плеера для компонентов Microsoft приложены отдельные `LICENSE.txt` и `NOTICE.txt`. Исходники и файлы игры Minecraft в SDK не входят.
