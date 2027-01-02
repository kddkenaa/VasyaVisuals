package vasya.visuals;

import java.util.*;
import java.util.function.BooleanSupplier;

/** Все настройки мода: разделы меню → функции → группы настроек. */
final class S {
    static final class Opt {
        final String key, name;
        float min, max, step;
        final float def;
        String[] choices;
        final Runnable action;
        float value;
        /** Лишние настройки прячутся, чтобы не было каши. */
        BooleanSupplier visible = () -> true;
        /** Кнопки-чипы стоят по две в ряд; у выбранного пресета подсветка. */
        boolean half;
        BooleanSupplier selected = () -> false;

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

    static final class Group {
        final String title;
        final List<Opt> opts = new ArrayList<>();
        boolean open;

        Group(String title, boolean open) {
            this.title = title;
            this.open = open;
        }
    }

    /** feature: номер в Config.enabled, либо flag: ключ настройки-выключателя, либо ни того ни другого. */
    static final class Module {
        final String name, desc, flag;
        final int category, feature;
        final List<Group> groups = new ArrayList<>();

        Module(int category, String name, String desc, int feature, String flag) {
            this.category = category;
            this.name = name;
            this.desc = desc;
            this.feature = feature;
            this.flag = flag;
        }

        boolean switchable() { return feature >= 0 || flag != null; }

        boolean isOn() { return feature >= 0 ? Config.enabled[feature] : flag != null && on(flag); }

        void toggle() {
            if (feature >= 0) Config.enabled[feature] = !Config.enabled[feature];
            else if (flag != null) set(flag, on(flag) ? 0 : 1);
        }
    }

    static final String[] CATEGORIES = {"Руки", "Эффекты", "Бой", "Мир", "HUD", "Стиль", "Метки"};
    private static final int HANDS = 0, FX = 1, COMBAT = 2, WORLD = 3, HUD = 4, STYLE = 5;

    static final List<Module> MODULES = new ArrayList<>();
    static final Map<String, Opt> ALL = new LinkedHashMap<>();
    static Module module;
    static Group group;

    static final String[] ON_OFF = {"выкл", "вкл"};
    static final String[] SWINGS = {"ваниль", "рубящий", "тычок", "вертушка", "боковой", "плавный", "без удара"};
    static final String[] COLOR_MODES = {"тема", "радуга", "свой"};
    static final String[] MODES = {"частицы", "3D", "оба"};

    static float f(String key) { return ALL.get(key).value; }
    static int i(String key) { return Math.round(ALL.get(key).value); }
    static boolean on(String key) { return i(key) == 1; }
    static void set(String key, float value) {
        Opt o = ALL.get(key);
        o.value = Math.clamp(value, o.min, o.max);
    }

    static final String[] TARGETS = {"все", "только игроки", "только мобы"};

    static void who(String prefix) {
        pick(prefix + ".who", "На ком", 0, TARGETS);
    }

    /** NPC без записи в списке игроков считаются мобами. */
    static boolean allowed(String prefix, net.minecraft.world.entity.Entity entity) {
        int mode = i(prefix + ".who");
        if (mode == 0) return true;
        var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
        boolean player = entity instanceof net.minecraft.world.entity.player.Player
                && connection != null && connection.getPlayerInfo(entity.getUUID()) != null;
        return (mode == 1) == player;
    }

    static void module(int category, String name, String desc, int feature, String flag) {
        module = new Module(category, name, desc, feature, flag);
        MODULES.add(module);
    }

    static void group(String title, boolean open) {
        group = new Group(title, open);
        module.groups.add(group);
    }

    private static Opt add(Opt o) {
        group.opts.add(o);
        if (o.action == null) ALL.put(o.key, o);
        return o;
    }

    /** Выключатель модуля, который не показывается строкой. */
    private static void hidden(String key, boolean def) {
        ALL.put(key, new Opt(key, "", def ? 1 : 0, 0, 1, 1, ON_OFF, null));
    }

    static Opt num(String key, String name, float def, float min, float max, float step) {
        return add(new Opt(key, name, def, min, max, step, null, null));
    }

    static Opt pick(String key, String name, int def, String... choices) {
        return add(new Opt(key, name, def, 0, choices.length - 1, 1, choices, null));
    }

    static Opt flag(String key, String name, boolean def) {
        return pick(key, name, def ? 1 : 0, ON_OFF);
    }

    static Opt button(String name, Runnable action) {
        return add(new Opt("", name, 0, 0, 0, 0, null, action));
    }

    static void color(String prefix, int mode) {
        pick(prefix + ".mode", "Цвет", mode, COLOR_MODES);
        String[] names = {"Красный", "Зелёный", "Синий"};
        String[] keys = {".r", ".g", ".b"};
        int[] defs = {0, 230, 255};
        for (int n = 0; n < 3; n++) {
            num(prefix + keys[n], names[n], defs[n], 0, 255, 1).visible = () -> i(prefix + ".mode") == 2;
        }
    }

    /** Цвет без альфы по настройкам с данным префиксом. */
    static int rgb(String prefix, float offset) {
        return switch (i(prefix + ".mode")) {
            case 1 -> java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 4000) / 4000f + offset, 0.75f, 1f) & 0xFFFFFF;
            case 2 -> i(prefix + ".r") << 16 | i(prefix + ".g") << 8 | i(prefix + ".b");
            default -> Config.color(offset);
        };
    }

    private static void hand(String p, String other, String name, String desc) {
        module(HANDS, name, desc, -1, p + "on");
        hidden(p + "on", true);
        group("Пресеты", true);
        String[] presets = {"Стандарт", "Маленькие", "PvP низко", "Меч вперёд", "Кино", "Аниме"};
        for (int n = 0; n < presets.length; n++) {
            int preset = n;
            Opt chip = button(presets[n], () -> ViewModel.preset(p, preset));
            chip.half = true;
            chip.selected = () -> ViewModel.matches(p, preset);
        }
        button("Сохранить мой", () -> ViewModel.saveMine(p)).half = true;
        button("Загрузить мой", () -> ViewModel.loadMine(p)).half = true;
        button("▶ Показать удар", () -> ViewModel.togglePreview(p));

        group("Положение", true);
        num(p + "x", "Вбок", 0, -0.8f, 0.8f, 0.02f);
        num(p + "y", "Высота", 0, -0.5f, 0.8f, 0.02f);
        num(p + "z", "Отдаление", 0, -0.2f, 1.2f, 0.02f);
        num(p + "size", "Размер", 1, 0.3f, 1.8f, 0.02f);

        group("Поворот", false);
        num(p + "rx", "Наклон", 0, -180, 180, 1);
        num(p + "ry", "Поворот", 0, -180, 180, 1);
        num(p + "rz", "Крен", 0, -180, 180, 1);
        num(p + "width", "Ширина", 1, 0.3f, 1.8f, 0.02f);

        group("Удар", false);
        pick(p + "swing", "Анимация", 0, SWINGS);
        num(p + "power", "Сила", 1, 0.2f, 2, 0.05f);
        num(p + "sharp", "Резкость", 1, 0.4f, 3, 0.05f);
        flag(p + "equip", "Доставание предмета", true);

        group("Прочее", false);
        flag(p + "noshield", "Не менять щит", true);
        flag(p + "empty", "Менять и пустую руку", false);
        button("Скопировать на другую руку", () -> ViewModel.copy(p, other));
    }

    private static void hudModule(int id, String desc) {
        module(HUD, Config.NAMES[id], desc, id, null);
        group("Вид", true);
        num("scale." + id, "Масштаб", 1, 0.5f, 2.5f, 0.05f);
    }

    static {
        hand("r.", "l.", "Правая рука", "Основной предмет");
        hand("l.", "r.", "Левая рука", "Щит, тотем и т.п.");

        module(FX, "Убийство", "Эффект при победе", Config.KILL, null);
        group("Основное", true);
        who("kill");
        pick("kill.sound", "Звук", 1, "нет", "опыт", "уровень", "колокол");
        num("kill.volume", "Громкость", 0.6f, 0.1f, 1, 0.1f).visible = () -> i("kill.sound") > 0;
        button("▶ Проверить эффект", Effects::test);
        group("Частицы", false);
        flag("kill.particles", "Частицы", true);
        pick("kill.style", "Форма", 5, "столб", "сфера", "кольца", "спираль", "фонтан", "всё сразу");
        pick("kill.particle", "Вид", 0, "искры", "тотем", "огонь", "огонь душ", "сердечки", "пыль темы");
        num("kill.amount", "Количество", 1, 0.25f, 3, 0.25f);
        num("kill.radius", "Радиус", 1.2f, 0.4f, 4, 0.1f);
        num("kill.size", "Размер", 1, 0.3f, 3, 0.1f);
        group("Столб света", false);
        flag("kill.beam", "Столб и волна", true);
        num("3d.beamHeight", "Высота", 6, 2, 20, 0.5f);
        num("3d.beamWidth", "Ширина", 0.6f, 0.2f, 2, 0.1f);
        group("Экран", false);
        flag("kill.text", "Надпись и серия", true);
        num("3d.flash", "Свечение краёв", 90, 0, 220, 10);

        module(FX, "Удар", "Вспышка при атаке", Config.BURST, null);
        group("3D кольцо", true);
        who("hit");
        flag("3d.hit", "Кольцо при ударе", true);
        group("Частицы", false);
        num("hit.count", "Пыль в сфере", 20, 0, 80, 2);
        num("hit.radius", "Радиус", 0.8f, 0.2f, 2.5f, 0.1f);
        num("hit.size", "Размер пыли", 0.6f, 0.2f, 2, 0.1f);
        num("hit.sparks", "Искры", 4, 0, 30, 1);

        module(FX, "Прыжок", "Волна под ногами", Config.JUMP, null);
        group("Основное", true);
        pick("3d.jumpMode", "Вид", 1, MODES);
        num("3d.jumpRadius", "Радиус 3D", 1.8f, 0.5f, 5, 0.1f).visible = () -> i("3d.jumpMode") > 0;
        group("Частицы", false);
        num("jump.speed", "Скорость", 0.22f, 0.05f, 0.6f, 0.01f);
        num("jump.life", "Время (тики)", 8, 3, 20, 1);

        module(FX, "Шлейф", "Лента за спиной", Config.TRAIL, null);
        group("Основное", true);
        pick("3d.trailMode", "Вид", 1, MODES);
        num("3d.trailTime", "Длина (сек)", 0.8f, 0.2f, 3, 0.1f).visible = () -> i("3d.trailMode") > 0;
        num("3d.trailHeight", "Высота", 0.9f, 0.1f, 1.8f, 0.1f).visible = () -> i("3d.trailMode") > 0;
        group("Частицы", false);
        num("trail.size", "Размер", 0.7f, 0.2f, 2, 0.1f);
        num("trail.radius", "Ширина", 0.35f, 0.1f, 1, 0.05f);

        module(FX, "Шляпа", "Видна от 3-го лица", Config.HAT, null);
        group("Основное", true);
        pick("3d.hatMode", "Вид", 1, MODES);
        num("hat.radius", "Радиус", 0.65f, 0.3f, 1.2f, 0.05f);
        num("hat.y", "Высота", 0.05f, -0.3f, 0.6f, 0.05f);

        module(FX, "Частицы мира", "Воздух вокруг тебя", Config.AMBIENT, null);
        group("Основное", true);
        pick("amb.type", "Вид", 0, "искры", "снег", "лепестки", "огоньки душ");
        num("amb.count", "Густота", 1, 1, 10, 1);
        num("amb.radius", "Радиус", 8, 3, 24, 1);

        module(COMBAT, "Прицел", "Свой прицел", Config.CROSSHAIR, null);
        group("Форма", true);
        pick("ch.shape", "Форма", 0, "крест", "точка", "круг", "крест+точка", "квадрат", "уголки",
                "Т-образный", "диагональный", "ромб", "галочка", "сердце", "звезда", "свой");
        num("ch.size", "Размер", 5, 1, 20, 1);
        num("ch.gap", "Зазор", 2, 0, 12, 1);
        num("ch.thick", "Толщина", 1, 0.25f, 5, 0.25f);
        group("Цвет", false);
        color("ch", 0);
        num("ch.alpha", "Непрозрачность", 255, 30, 255, 5);
        flag("ch.outline", "Чёрная обводка", true);
        group("Поведение", false);
        flag("ch.charge", "Кольцо зарядки", true);
        flag("ch.target", "Краснеет на цели", true);
        num("ch.dyn", "Расширение в беге", 3, 0, 12, 1);
        num("ch.spin", "Вращение", 0, -5, 5, 0.25f);

        module(COMBAT, "Хитмаркер", "Крестик попадания", Config.HITMARKER, null);
        group("Вид", true);
        who("mark");
        num("mark.size", "Длина", 4, 2, 12, 1);
        num("mark.gap", "Зазор", 4, 1, 12, 1);
        num("mark.time", "Время (мс)", 250, 100, 800, 25);

        module(COMBAT, "Панель цели", "Имя и здоровье", Config.TARGET, null);
        group("Вид", true);
        who("panel");
        num("scale." + Config.TARGET, "Масштаб", 1, 0.5f, 2.5f, 0.05f);

        module(COMBAT, "Метка цели", "Кольцо вокруг моба", Config.ESP, null);
        group("3D кольцо", true);
        who("esp");
        flag("3d.target", "Кольцо", true);
        num("3d.targetSpeed", "Скорость", 1, 0.2f, 4, 0.1f);
        group("Огоньки", false);
        flag("esp.particles", "Огоньки", false);
        num("esp.speed", "Скорость", 0.25f, 0.05f, 0.8f, 0.05f);
        num("esp.size", "Размер", 0.5f, 0.2f, 1.5f, 0.05f);

        module(COMBAT, "Мало здоровья", "Красные края экрана", Config.LOWHP, null);
        group("Вид", true);
        num("low.hp", "Порог (HP)", 6, 2, 16, 1);
        num("low.alpha", "Яркость", 110, 30, 220, 10);

        module(WORLD, "Небо", "Свой цвет неба", Config.SKY, null);
        group("Живое небо", true);
        pick("sky.style", "Небо", 1, Sky.names());
        num("sky.speed", "Скорость", 1, 0.2f, 3, 0.1f);
        num("sky.stars", "Звёзды", 250, 0, 600, 25);
        group("Цвет", false);
        color("sky", 2);

        module(WORLD, "Чанки", "Анимация загрузки", Config.CHUNKS, null);
        group("Анимация", true);
        pick("chunk.mode", "Вид", 0, ChunkAnim.MODES);
        num("chunk.time", "Длительность (мс)", 900, 300, 2500, 100);
        num("chunk.height", "Высота", 48, 8, 96, 8);

        module(WORLD, "Время и погода", "Только у тебя", Config.TIME, null);
        group("Основное", true);
        num("time.hour", "Время суток (час)", 18, 0, 23, 1);
        pick("time.weather", "Погода", 0, "как есть", "ясно", "дождь", "гроза");

        module(WORLD, "Подсветка блока", "Блок под прицелом", Config.BLOCK, null);
        group("Цвет", true);
        color("blk", 0);
        group("Вид", false);
        num("blk.fill", "Заливка", 50, 0, 200, 5);
        num("blk.edge", "Яркость рамки", 255, 0, 255, 5);
        num("blk.thick", "Толщина рамки", 0.012f, 0.002f, 0.06f, 0.002f);
        group("Анимация", false);
        num("blk.smooth", "Перетекание", 14, 2, 40, 1);
        num("blk.pulse", "Пульсация", 0.3f, 0, 1, 0.05f);
        flag("blk.vanilla", "Ванильная рамка", false);

        hudModule(Config.WATERMARK, "FPS и пинг");
        hudModule(Config.INFO, "Координаты, скорость");
        hudModule(Config.LIST, "Что включено");
        hudModule(Config.KEYS, "WASD и прыжок");
        hudModule(Config.EFFECTS, "Зелья и время");
        hudModule(Config.COMPASS, "Стороны света");
        hudModule(Config.CPS, "Клики в секунду");
        hudModule(Config.ARMOR, "Броня и прочность");
        hudModule(Config.COOLDOWN, "Шкала заряда атаки");
        num("cd.width", "Длина", 40, 16, 120, 2);
        num("cd.height", "Толщина", 3, 1, 10, 1);
        flag("cd.hide", "Прятать, когда заряжено", true);
        flag("cd.percent", "Проценты", false);
        color("cd", 0);

        module(STYLE, "Цвета темы", "Тема и перелив", -1, null);
        group("Тема", true);
        pick("ui.theme", "Тема", 0, Config.THEME_NAMES);
        num("ui.speed", "Скорость перелива", 1, 0, 4, 0.25f);
        num("ui.alpha", "Фон HUD", 112, 0, 230, 5);
        String[][] channels = {{".r", "красный"}, {".g", "зелёный"}, {".b", "синий"}};
        int[][] defs = {{120, 80, 255}, {0, 255, 200}};
        for (int n = 0; n < 2; n++) {
            group("Своя тема: цвет " + (n + 1), false);
            for (int c = 0; c < 3; c++) {
                num("c" + (n + 1) + channels[c][0], channels[c][1], defs[n][c], 0, 255, 1);
            }
        }

        module(STYLE, "3D свечение", "Общее для 3D фигур", -1, null);
        group("Цвет", true);
        color("3d", 0);
        num("3d.alpha", "Яркость", 170, 40, 255, 5);
        num("3d.time", "Время вспышек (сек)", 0.8f, 0.3f, 3, 0.1f);

        Extra.setup();
        Sounds.setup();
        Marks.setup();
        Panels.setup();
        Cosmetics.setup();

        module(HANDS, "Щит", "Не закрывает обзор", -1, null);
        group("Щит", true);
        flag("shield.on", "Маленький щит", true);
        num("shield.size", "Размер", 0.55f, 0.2f, 1, 0.05f);
        num("shield.lift", "Выше / ниже", 0.08f, -0.4f, 0.5f, 0.02f);
        module(HANDS, "Скрыть свою броню", "Видно твой скин", -1, "hide.on");
        group("Что скрывать", true);
        flag("hide.on", "Скрывать броню", false);
        flag("hide.head", "Шлем", true);
        flag("hide.chest", "Нагрудник и элитры", true);
        flag("hide.legs", "Штаны", true);
        flag("hide.feet", "Ботинки", true);

        module(HANDS, "Огонь", "Не закрывает обзор", -1, "fire.hide");
        group("Огонь", true);
        flag("fire.hide", "Убрать огонь с экрана", true);
    }
}
