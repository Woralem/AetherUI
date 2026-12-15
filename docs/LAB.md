# Aether Lab · руководство 3.0

В демомоде используйте **K → Studio → Aether Lab**. Экран [LabScreen](../src/demo/java/dev/aetherui/client/screen/LabScreen.java) показывает две маски, анимацию, смену ширины, темы, три режима фона и измерения. Код ядра не назначает горячие клавиши.

На верхнем графике виден отклик Spring.SMOOTH на единичную ступень за 400 мс. Кривая прорисовывается при входе и при смене палитры. У неё нет фонового цикла. История ниже отображает измеренное время подготовки интерфейса.

## Короткое адаптивное окно

Текущий внешний мод использует [Aether.menu](../example/src/main/java/example/Counter.java). Ниже показан вариант с наследованием UiScreen. Такое окно создаётся через `new CounterScreen(parent, new UiWindow(580, 330))`. Сохраняйте UiWindow между открытиями, чтобы запомнить положение и размер.

```java
import dev.aetherui.client.render.UiWindow;
import dev.aetherui.client.ui.*;
import static dev.aetherui.client.ui.Ui.*;
import net.minecraft.client.gui.screens.Screen;

public final class CounterScreen extends UiScreen {
    public CounterScreen(Screen parent, UiWindow layout) {
        super("Counter", 580, 330, parent, layout);
        var clicks = State.of(0);
        var lagoon = State.of(false);
        var action = Style.DEFAULT.radius(8).hover(1,.12f);
        responsive(316).transitions(Spring.SMOOTH);
        content(column(
            label("Счётчик").font(22,false,0xffe2eaff).height(32),
            label(() -> "Нажатий   " + clicks.get()).font(24,false,-1).height(38),
            toggle("Тема Lagoon",lagoon),
            row(button("Добавить", () -> clicks.set(clicks.get()+1)).primary().style(action).grow(1),
                button("Сброс", () -> clicks.set(0)).style(action).grow(1))
                .stackBelow(400).gap(12).grow(1).align(Align.CENTER)
        ).padding(24).gap(12).theme(() -> lagoon.get()?Theme.LAGOON:Theme.IRIS)
            .panel().style(Style.DEFAULT.radius(16)));
    }
}
```

`responsive(316)` позволяет менять логическую ширину от 316 до 580. Ниже минимума окно масштабируется целиком. В этом режиме изменение размера мышью определяется горизонтальным перемещением. В остальных окнах сохраняется прежнее масштабирование с постоянными пропорциями. `viewportWidth()` возвращает текущую логическую ширину. У `row(...).stackBelow(400)` при внутренней ширине меньше 400 дочерние узлы образуют колонку и растягиваются поперёк неё. Учитывайте высоту дочерних элементов в обоих режимах.

## Движение и видимость

- `transitions(Spring.SMOOTH)` включает плавный вход, переход между деревьями при повторном вызове content и движение при reflow. При смене дерева фокус получает новое дерево. Для появления и скрытия части окна используйте `node.visibleWhen(State.of(true))` и храните состояние отдельно. Скрываемый узел сразу освобождает место и перестаёт принимать ввод.
- `Spring.BOUNCY` допускает небольшой перелёт цели. Для своей кривой задайте частоту в герцах и относительное затухание от 0 исключительно до 1 включительно. У кнопки стиль hover задаёт масштаб и долю подсветки. Для наведения используется базовый прямоугольник. При перестроении разметки клики учитывают текущее положение элемента.
- Для собственных последовательностей используйте Timeline. Метод get читает State, поэтому он обновляет только связанные узлы. Вызов advance выполняйте в onFrame. При паузе пропускайте вызов. Встроенные эффекты отключает `animations().set(false)`.

```java
private final Timeline light = new Timeline(0)
    .to(1, .30, Timeline.Curve.EASE_OUT)
    .hold(.12)
    .to(0, .50, Timeline.Curve.SMOOTH)
    .loop();

@Override protected void onFrame(double seconds) {
    if (animations().get()) light.advance(seconds);
}
```

Для прозрачности команд есть `canvas.layer(0, 0, light.get(), painter)`. Маски описаны в [GRAPHICS.md](GRAPHICS.md).

## Темы и горячая перезагрузка

Встроены Iris, Lagoon и Sakura. Ближайший узел с `theme(...)` задаёт палитру поддерева. Вызывайте `panel()`, чтобы залить фон цветом panel. Явные цвета в font, background, gradient и собственном canvas имеют приоритет. Базовые виджеты используют цвета палитры. Сложные компоненты Control получают акцент, остальные цвета могут определять сами. Для стилей используйте один неизменяемый объект Style в нескольких кнопках.

У Lab три сдержанные палитры с акцентами Iris, Lagoon и Sakura. В Lab можно переопределить Iris. Создайте в каталоге профиля `config/aether-lab.properties`. Поддерживаются ключи accent, panel, control, text, muted, surface с цветами #RRGGBB или #RRGGBBAA. Пример есть в [INSTALL.md](INSTALL.md). Проверка маленького локального файла идёт в потоке клиента раз в 750 мс, пока открыт Lab. Ошибочная запись сохраняет последнюю рабочую палитру. Удаление файла возвращает исходную. Доступ к внешнему файлу в вашем моде включается явно.

```java
var live = new Theme.Live(path, Theme.IRIS);
var root = column(label("Настройки")).theme(live.state()).panel();
```

Храните live в поле и вызывайте `live.poll()` из tick после super.tick. Текст последней ошибки доступен в `live.error()`. Для палитры в памяти достаточно `State.of(Theme.IRIS)` и метода set.

## Профилировщик

```java
profiler().enabled(true);
var report = profiler().snapshot();
var expensive = report.components().stream().limit(6).toList();
var gpu = gpuStats();
```

При включённой записи профилировщик хранит 120 последних измерений compose. Lab показывает медиану, 95-й процентиль и график последних 60 кадров. Высота нормируется по p95. Персиковый цвет отмечает значения выше масштаба графика. Открытие окна и разогрев могут дать выбросы. В Lab после прогрева нажмите «Сброс».

Узлы можно назвать через `node.id("preview")`. «По узлам» сортирует суммарное время подготовки команд с начала записи или сброса. Одинаковые имена объединяются. Повторное использование кэша не добавляет вызов. Сбор данных, сам график и драйвер тоже требуют времени. Для основной версии мода запись по умолчанию выключена.

| Метрика | Что измеряется |
| --- | --- |
| Draws | Число групп вывода геометрии в текущем пакете. Дополнительные проходы размытия считаются отдельно |
| Quads | Количество экземпляров в пакете |
| Uploads | Записи буфера геометрии с открытия или сброса счётчика в Lab |
| Blur | Объём промежуточных RGBA8-текстур в десятичных МБ |
| `gpuStats().bytesWritten()` | Накопленный объём записей геометрии в байтах |
| `gpuStats().transforms()` | Число обновлений матрицы окна и размера кадра |
| `gpuStats().draws()` | Выполненные вызовы рисования экземпляров |
| `gpuStats().blurPasses()` | Выполненные проходы подготовки размытия |
| `batchStats().uploads()` | Загрузки текстур атласа, картинок и масок |
| `regionStats()` | Обновлённые и повторно использованные области, запросы фона |

Таймер compose измеряет работу потока клиента до исполнения команд рисования. Время исполнения шейдеров и FPS измеряйте отдельно. Подробнее о стенде в [PERFORMANCE.md](PERFORMANCE.md).
