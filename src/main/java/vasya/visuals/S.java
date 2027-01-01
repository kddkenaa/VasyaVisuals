package vasya.visuals;

import java.util.*;

/** Все гибкие настройки мода: страницы меню и значения. */
final class S {
    static final class Opt {
        final String key, name;
        final float min, max, step, def;
        final String[] choices;
        final Runnable action;
        float value;

        private Opt(String key, String name, float def, float min, float max, float step,
                    String[] choices, Runnable action) {
            this.key = key;
            this.name = name;
            this.def = this.value = def;
            this.min = min;
            this.max = max;
            this.step = step;
            this.choices = choices;
            this.action = action;
        }
    }

    record Page(String title, List<Opt> opts) {}

    static final List<Page> PAGES = new ArrayList<>();
    static final Map<String, Opt> ALL = new LinkedHashMap<>();
    private static List<Opt> page;

    static final String[] ON_OFF = {"выкл", "вкл"};
    static final String[] SWINGS = {"ваниль", "рубящий", "тычок", "вертушка", "боковой", "плавный", "без удара"};
    static final String[] MODES = {"частицы", "3D", "оба"};
    static final String[] COLOR_MODES = {"тема", "радуга", "свой"};

    static float f(String key) { return ALL.get(key).value; }
    static int i(String key) { return Math.round(ALL.get(key).value); }
    static boolean on(String key) { return i(key) == 1; }
    static void set(String key, float value) {
        Opt o = ALL.get(key);
        o.value = Math.clamp(value, o.min, o.max);
    }

    private static void page(String title) {
        page = new ArrayList<>();
        PAGES.add(new Page(title, page));
    }

    private static void add(Opt o) {
        page.add(o);
        if (o.action == null) ALL.put(o.key, o);
    }

    private static void num(String key, String name, float def, float min, float max, float step) {
        add(new Opt(key, name, def, min, max, step, null, null));
    }

    private static void pick(String key, String name, int def, String... choices) {
        add(new Opt(key, name, def, 0, choices.length - 1, 1, choices, null));
    }

    private static void flag(String key, String name, boolean def) {
        pick(key, name, def ? 1 : 0, ON_OFF);
    }

    static void button(String name, Runnable action) {
        add(new Opt("", name, 0, 0, 0, 0, null, action));
    }

    private static void color(String prefix, int mode) {
        pick(prefix + ".mode", "Цвет", mode, COLOR_MODES);
        num(prefix + ".r", "Свой: красный", 0, 0, 255, 1);
        num(prefix + ".g", "Свой: зелёный", 230, 0, 255, 1);
        num(prefix + ".b", "Свой: синий", 255, 0, 255, 1);
    }

    /** Цвет без альфы по настройкам с данным префиксом. */
    static int rgb(String prefix, float offset) {
        return switch (i(prefix + ".mode")) {
            case 1 -> java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 4000) / 4000f + offset, 0.75f, 1f) & 0xFFFFFF;
            case 2 -> i(prefix + ".r") << 16 | i(prefix + ".g") << 8 | i(prefix + ".b");
            default -> Config.color(offset);
        };
    }

    private static void hand(String p, String other, String title) {
        page(title);
        flag(p + "on", "Включить", true);
        button("▶ Показать удар", () -> ViewModel.togglePreview(p));
        num(p + "x", "Вбок (наружу)", 0, -1.5f, 1.5f, 0.02f);
        num(p + "y", "Вверх / вниз", 0, -1.5f, 1.5f, 0.02f);
        num(p + "z", "Ближе / дальше", 0, -1.5f, 1.5f, 0.02f);
        num(p + "rx", "Наклон", 0, -180, 180, 1);
        num(p + "ry", "Поворот", 0, -180, 180, 1);
        num(p + "rz", "Крен", 0, -180, 180, 1);
        num(p + "size", "Размер", 1, 0.2f, 2, 0.02f);
        num(p + "width", "Ширина", 1, 0.2f, 2, 0.02f);
        pick(p + "swing", "Анимация удара", 0, SWINGS);
        num(p + "power", "Сила удара", 1, 0.2f, 2, 0.05f);
        num(p + "sharp", "Резкость удара", 1, 0.4f, 3, 0.05f);
        flag(p + "equip", "Анимация доставания", true);
        String[] presets = {"Стандарт", "Маленькие руки", "PvP (низко)", "Меч вперёд", "Кино", "Аниме"};
        for (int n = 0; n < presets.length; n++) {
            int preset = n;
            button("Пресет: " + presets[n], () -> ViewModel.preset(p, preset));
        }
        button("Скопировать на другую руку", () -> ViewModel.copy(p, other));
        button("Сохранить как мой пресет", () -> ViewModel.saveMine(p));
        button("Загрузить мой пресет", () -> ViewModel.loadMine(p));
    }

    static {
        hand("r.", "l.", "Правая рука");
        hand("l.", "r.", "Левая рука");

        page("Блок");
        color("blk", 0);
        num("blk.fill", "Прозрачность заливки", 50, 0, 200, 5);
        num("blk.edge", "Яркость рамки", 255, 0, 255, 5);
        num("blk.thick", "Толщина рамки", 0.012f, 0.002f, 0.06f, 0.002f);
        num("blk.smooth", "Скорость перетекания", 14, 2, 40, 1);
        num("blk.pulse", "Пульсация", 0.3f, 0, 1, 0.05f);
        flag("blk.vanilla", "Оставить ванильную рамку", false);

        page("Прицел");
        pick("ch.shape", "Форма", 0, "крест", "точка", "круг", "крест + точка", "квадрат", "уголки");
        num("ch.size", "Размер", 5, 1, 20, 1);
        num("ch.gap", "Зазор", 2, 0, 12, 1);
        num("ch.thick", "Толщина", 1, 1, 5, 1);
        color("ch", 0);
        num("ch.alpha", "Непрозрачность", 255, 30, 255, 5);
        flag("ch.outline", "Чёрная обводка", true);
        flag("ch.charge", "Кольцо зарядки удара", true);
        flag("ch.target", "Краснеет на цели", true);
        num("ch.dyn", "Расширение при беге", 3, 0, 12, 1);
        num("ch.spin", "Вращение", 0, -5, 5, 0.25f);

        page("Убийство");
        pick("kill.style", "Эффект", 5, "столб", "взрыв-сфера", "кольца", "спираль", "фонтан", "всё сразу");
        pick("kill.particle", "Частицы", 0, "искры", "тотем", "огонь", "огонь душ", "сердечки", "пыль темы");
        num("kill.amount", "Количество", 1, 0.25f, 3, 0.25f);
        num("kill.radius", "Радиус", 1.2f, 0.4f, 4, 0.1f);
        num("kill.size", "Размер частиц", 1, 0.3f, 3, 0.1f);
        pick("kill.sound", "Звук", 1, "нет", "опыт", "уровень", "колокол");
        num("kill.volume", "Громкость", 0.6f, 0.1f, 1, 0.1f);
        flag("kill.text", "Надпись и серия", true);
        button("▶ Проверить эффект", Effects::test);

        page("Удар");
        num("hit.count", "Частиц в сфере", 20, 0, 80, 2);
        num("hit.radius", "Радиус сферы", 0.8f, 0.2f, 2.5f, 0.1f);
        num("hit.size", "Размер пыли", 0.6f, 0.2f, 2, 0.1f);
        num("hit.sparks", "Искры", 4, 0, 30, 1);
        num("mark.size", "Хитмаркер: длина", 4, 2, 12, 1);
        num("mark.gap", "Хитмаркер: зазор", 4, 1, 12, 1);
        num("mark.time", "Хитмаркер: мс", 250, 100, 800, 25);

        page("Мир");
        num("jump.speed", "Прыжок: скорость волны", 0.22f, 0.05f, 0.6f, 0.01f);
        num("jump.life", "Прыжок: время (тики)", 8, 3, 20, 1);
        num("trail.size", "Шлейф: размер", 0.7f, 0.2f, 2, 0.1f);
        num("trail.radius", "Шлейф: ширина", 0.35f, 0.1f, 1, 0.05f);
        num("hat.radius", "Шляпа: радиус", 0.65f, 0.3f, 1.2f, 0.05f);
        num("hat.y", "Шляпа: высота", 0.05f, -0.3f, 0.6f, 0.05f);
        num("amb.count", "Частицы мира: густота", 1, 1, 10, 1);
        num("amb.radius", "Частицы мира: радиус", 8, 3, 24, 1);
        num("esp.speed", "Огоньки цели: скорость", 0.25f, 0.05f, 0.8f, 0.05f);
        num("esp.size", "Огоньки цели: размер", 0.5f, 0.2f, 1.5f, 0.05f);

        page("3D эффекты");
        color("3d", 0);
        num("3d.alpha", "Яркость", 170, 40, 255, 5);
        num("3d.time", "Время вспышек (сек)", 0.8f, 0.3f, 3, 0.1f);
        num("3d.jumpRadius", "Прыжок: радиус", 1.8f, 0.5f, 5, 0.1f);
        flag("3d.target", "Кольцо вокруг цели", true);
        num("3d.targetSpeed", "Кольцо: скорость", 1, 0.2f, 4, 0.1f);
        flag("3d.hit", "Кольцо при ударе", true);
        num("3d.beamHeight", "Убийство: высота столба", 6, 2, 20, 0.5f);
        num("3d.beamWidth", "Убийство: ширина столба", 0.6f, 0.2f, 2, 0.1f);
        num("3d.flash", "Убийство: вспышка экрана", 90, 0, 220, 10);
        pick("3d.jumpMode", "Прыжок: вид", 1, MODES);
        pick("3d.hatMode", "Шляпа: вид", 1, MODES);
        pick("3d.trailMode", "Шлейф: вид", 1, MODES);
        num("3d.trailTime", "Шлейф: длина (сек)", 0.8f, 0.2f, 3, 0.1f);
        num("3d.trailHeight", "Шлейф: высота", 0.9f, 0.1f, 1.8f, 0.1f);
        button("▶ Проверить убийство", Effects::test);

        page("Стиль HUD");
        num("ui.alpha", "Фон панелей", 112, 0, 230, 5);
        num("ui.speed", "Скорость перелива", 1, 0, 4, 0.25f);
        num("c1.r", "Своя тема 1: красный", 120, 0, 255, 1);
        num("c1.g", "Своя тема 1: зелёный", 80, 0, 255, 1);
        num("c1.b", "Своя тема 1: синий", 255, 0, 255, 1);
        num("c2.r", "Своя тема 2: красный", 0, 0, 255, 1);
        num("c2.g", "Своя тема 2: зелёный", 255, 0, 255, 1);
        num("c2.b", "Своя тема 2: синий", 200, 0, 255, 1);
        for (int id : Config.HUD_IDS) {
            num("scale." + id, "Масштаб: " + Config.NAMES[id], 1, 0.5f, 2.5f, 0.05f);
        }
    }
}
