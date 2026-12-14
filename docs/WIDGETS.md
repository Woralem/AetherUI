# Новые компоненты Aether UI 2.2

В запущенной игре откройте **K → Studio → Компоненты**. [GalleryScreen.java](../src/demo/java/dev/aetherui/client/screen/GalleryScreen.java) показывает все перечисленные элементы. Он собирается отдельно от ядра. Используйте в своём моде `UiScreen`, типы `dev.aetherui.client.ui.*` и статические импорты `Ui.*`, `Components.*`. Модель ввода и разметки описана в [COMPONENTS.md](COMPONENTS.md).

## Выбор, подсказки и события

```java
import dev.aetherui.client.ui.*;
import static dev.aetherui.client.ui.Ui.*;
import static dev.aetherui.client.ui.Components.*;
import net.minecraft.client.gui.screens.Screen;
import java.util.List;
import java.util.Set;

public final class OptionsPanel extends UiScreen {
    public OptionsPanel(Screen parent) {
        super("Тема", 520, 440, parent);
        var names = List.of("Iris", "Denim", "Ocean", "Mint");
        var theme = State.of(0);
        var flags = State.<Set<Integer>>of(Set.of(0, 2));
        var saved = State.of("Здесь появится тема");
        var save = button("Применить", () -> toast(names.get(theme.get())))
            .tooltip("Показать выбранную тему")
            .context(new Ui.Action("Сбросить", () ->
                confirm("Вернуть Iris?", () -> theme.set(0))));
        content(column(
            label("Тема").font(22, true, 0xffffffff).height(36),
            dropdown(names, theme),
            comboBox(names, theme),
            multiSelect(List.of("Тени", "Контур", "Свет"), flags),
            row(
                button("Перетащи", () -> {}).drag(() -> names.get(theme.get())).grow(1),
                button(saved::get, () -> {}).drop(saved::set).grow(1)
            ).height(44).gap(12),
            spacer(), save.primary()
        ).padding(24).gap(12).background(0xff202339, 22));
    }
}
```

- Dropdown хранит выбранный индекс в `State<Integer>`. В ComboBox откройте список и начните вводить запрос. Поиск проходит по подстроке без учёта регистра. Работают Backspace, Enter, стрелки, колесо и Esc.
- MultiSelect хранит неизменяемое множество индексов. Меню остаётся открытым после выбора пункта, его можно закрыть нажатием снаружи или Esc.
- Вызов `tooltip(text)` показывает подсказку после 450 мс наведения. `context(new Ui.Action(...), ...)` открывает меню по ПКМ.
- `toast(text)` показывает уведомление на 2,8 с. Новое сообщение заменяет предыдущее. `confirm(text, action)` ждёт подтверждения, изначально фокус находится на отмене.
- Для собственной модальной формы используйте `modal(column(...), 420, 220)` и `dismissModal()`. Одновременно поддерживается одна модальная форма. Ввод направляется в её дерево. Esc закрывает меню, затем снимает фокус поля и закрывает форму.
- Перенос начинается после перемещения на пять логических единиц с нажатой левой кнопкой мыши. Данные передаются строкой. Для сложных объектов можно передать их идентификатор и получить объект из собственной модели.

## Вкладки и боковое меню

```java
var page = State.of(0);
var names = List.of("Обзор", "Оформление", "Данные");
var top = tabs(names, page);
var side = sidebar(names, page).width(196);
var current = label(() -> names.get(page.get()));
```

Оба компонента используют одинаковую модель индекса. Вкладки занимают горизонтальный ряд, боковое меню — колонку. Простые подписи меняются через State. Для замены дерева при смене страницы вызывайте `content` из `tick()` по факту изменения индекса. Храните редактируемые значения в полях вне метода компоновки. Пример находится в `GalleryScreen.mount()`.

## Выбор цвета

```java
var tint = State.of(0xff885cf4);
var picker = colorPicker(tint);
var hex = label(() -> ColorPicker.hex(tint.get()));
```

Внутри кода формат цвета — ARGB. В поле для пользователя принят порядок CSS `#RRGGBB` или `#RRGGBBAA` с альфой в конце. Нажмите на текст цвета и наберите шесть цифр с Enter либо восемь цифр. Разрешена вставка из буфера обмена, Esc отменяет незавершённый ввод. Альфа-канал регулируется отдельной полосой. Для компонента отведите ширину от 260 и высоту от 320 логических единиц.

## Таблица с поиском

```java
var query = State.of("");
var selected = State.of(-1);
var table = new DataTable(List.of("Имя", "Размер"),
    List.of(List.of("Iris", "12"), List.of("Ocean", "3")), query, selected);
var panel = column(
    field("Поиск", query),
    control(table).height(0).grow(1),
    label(() -> "Найдено  " + table.matches())
).gap(12);
```

Таблица принимает снимок данных. Поиск идёт по всем столбцам. Нажатие на заголовок сортирует столбец, повторное меняет направление. Для числового порядка все видимые значения столбца должны быть числами с точкой или целыми. При изменении порядка и фильтра выбранный индекс остаётся индексом исходной строки. Рисуются только видимые строки. Колесо прокручивает таблицу. Внешнюю сортировку выполняйте вызовом `sortBy(column, descending)`, затем `invalidate()` соответствующего узла или `reflow()` экрана.

## Графики

```java
var type = State.of(0);
var data = State.of(new double[] {12, 30, 18, 42});
var mode = tabs(List.of("Линия", "Столбцы", "Кольцо"), type);
var plot = chart(() -> Plot.values()[type.get()], data, accent()).height(210);
```

Поддерживаются LINE, BARS и DONUT. Кольцо отображает доли положительных значений и их сумму. Для обновления положите в State новый массив. Данные одной серии должны быть конечными числами. Линии и столбцы допускают отрицательные значения.

## Документы и изображения

```java
var help = markdown("## Управление\n- **Колесо** меняет масштаб\n> Home сбрасывает вид");
var view = viewer(image).height(260);
```

Разметка включает заголовки 1–3 уровней, выделение двойными звёздочками, маркеры, цитаты, однострочный код и блоки с тройным обратным апострофом. Это ограниченный формат справки. HTML, переходы по ссылкам, вложенные документы и внешние ресурсы не обрабатываются. Колесо прокручивает документ.

`viewer(UiImage)` вписывает картинку, колесо увеличивает её у курсора до 16×. При нажатой левой кнопке можно перемещать увеличенную картинку. Нажмите на просмотрщик, затем Home или 0 для сброса. О загрузке PNG, JPEG и простых SVG см. [GRAPHICS.md](GRAPHICS.md).

## Собственные компоненты

Реализуйте интерфейс `Control` и передайте его в `Ui.control(instance)`. Рисуйте в `paint` с учётом полученных границ, обработайте `press`, `drag`, `click`, `wheel`, `key` и `type` при необходимости. При изменениях через State связанные области обновляются автоматически. Для собственного изменяемого объекта вызовите `node.invalidate()` после внешнего изменения.
