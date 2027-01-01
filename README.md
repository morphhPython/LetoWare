<div align="center">
  <img src="assets/logo.svg" alt="LetoWare" width="128" height="128">

  <h1>LetoWare</h1>

  <p>Клиент для Minecraft 1.21.11 на Fabric.<br>
  146 модулей, HUD-редактор, скины предметов и один лоадер.</p>

  <p>
    <img src="https://img.shields.io/badge/Minecraft-1.21.11-3C8527?style=for-the-badge&logo=minecraft&logoColor=white" alt="Minecraft 1.21.11">
    <img src="https://img.shields.io/badge/Fabric-0.20.1-DBB69B?style=for-the-badge" alt="Fabric Loader 0.20.1">
    <img src="https://img.shields.io/badge/Java-21-E76F00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21">
    <img src="https://img.shields.io/badge/version-2.0.8-2FD97A?style=for-the-badge" alt="2.0.8">
    <img src="https://img.shields.io/badge/license-All%20Rights%20Reserved-B0413E?style=for-the-badge" alt="All Rights Reserved">
  </p>

  <p>
    <a href="https://github.com/morphhPython/LetoWare/releases/latest"><img src="https://img.shields.io/badge/Скачать-LetoWareLoader.exe-2FD97A?style=for-the-badge&logo=windows&logoColor=white" alt="Скачать LetoWareLoader.exe"></a>
    <a href="https://t.me/horuqe"><img src="https://img.shields.io/badge/Telegram-@horuqe-26A5E4?style=for-the-badge&logo=telegram&logoColor=white" alt="Telegram"></a>
  </p>
</div>

---

## Что нового в 2.0.8

- **Speed FunTime** — режим под Polar: `STOP_DESTROY_BLOCK` по блоку под ногами, sneak-инпут (`PlayerInputC2SPacket`) и буст 1.16× на земле вне прыжка — слив Speed 7bps (Polar exempt sneak/breakblock).
- **KillAura Wall aim** — опция: при цели за блоками pitch уводится наполовину к −45°, луч не читает стену (обход через стены SpookyTime).
- **README** — актуальные версии и changelog.

## Что нового в 2.0.7

- **BlockOutline** — подсветка блока под прицелом: контур / заливка / оба, расширение, прозрачность заливки, цвет темы или свой.
- **LegitAura Multipoint** — точка прицела меняется между ногами, грудью и головой каждые 120–300 мс.
- **AutoSwap** — если нужный предмет уже в оффхенде, пустой PICKUP-цикл пропускается (порядок чередования сохраняется).
- **InfoHUD** — TPS и пинг в строке, время и FPS внутри панели (ширина 236 px, FPS больше не выезжает за панель).

## Что нового в 2.0.6

- **KillAura Multipoint** — точка прицела перескакивает между ногами, грудью и головой каждые 50–150 мс: MX/SpookyTime rotation-чек флагает неподвижную цель (слив yougame 17.04.2026).
- **NoSlow FUNTIME** — новый режим: повторный выбор текущего слота, пока активна главная рука — Polar/FunTime NoSlow bypass.
- **Scaffold Bridge packet** — при движении вперёд на земле отправляется `START_DESTROY_BLOCK` по блоку под ногами — FunTime/Grim movement bypass.
- **AutoTotem Click mode** — перестановка через `PICKUP`-клики в слот 45 (оффхенд) со `STOP/START_SPRINTING` вокруг — обходной путь FunTime/Grim.
- **AutoSwap** — новый модуль: по клавише меняет два выбранных предмета в оффхенде (золотое яблоко, зачар. яблоко, щит, тотем, шар, жемчуг), чередуя их; тот же click-байпас.
- **Spider** — профиль SpookyTime поднят до 0.30 (MX spider bypass).
- **Disabler** — профили Polar и DexLand с автодетектом по хосту.
- **Zoom** — hold-bind: включается на нажатие клавиши и выключается на отпускание (`Module.holdBind()` + `InputPoller`).
- **README** — восстановлен список изменений 2.0.5 (он потерялся при подмене версии) и актуальный состав модулей.

## Что нового в 2.0.5

- **Исправлен вылет меча** — `HeldItemRendererMixin` вызывал `ci.cancel()` без `cancellable = true`; скин меча больше не крашит игру при взятии в руку (автотест: 260 тиков без краша).
- **Профили DexLand и Polar** — новые `ServerProfile.DEXLAND` / `POLAR` (reach 2.995, cap 32°/tick, строгий GCD, timer 1.03, hitbox 1.05) и автодетект по адресу (`dexland`, `polar`).
- **NeuroAim** — поток ротаций под SpookyTime (Grim fork + MX): дистанционная скорость, pitch 0.5× yaw, лимит 280°/300° на AimModulo360, GCD, jitter, дыхательный синус, overshoot, post-hit сдвиг 4 тика и свай на цели.
- **KillAura** — Aim style Neuro/Smooth, Pause on use, Hit hold, Smooth release, продолжение ротации между сменами цели.
- **Velocity** — режим GrimSkip: ест нокбэк только в тиках, которые Grim не верифицирует (лестницы, паутина/порошковый снег, фейерверк в глайде).
- **Zoom** — FOV 1.25–8×, плавный вход, снижение чувствительности мыши (`MouseMixin`), синхронизация с проекцией ESP.
- **AutoMLG** — водяной клатч: сам берёт ведро, смотрит под ноги, ставит воду на ближайший твёрдый блок и возвращает слот.
- **Crosshair** — 4 стиля (Cross / CrossDot / Dot / Circle), длина, зазор, толщина, обводка, swing kick, акцент темы на цели; ванильный прицел скрывается.
- **Halo** — парящее гало над головой: два кольца с контрвращением, покачивание, тема/свой цвет, друзья выделяются.
- **TargetHUD** — абсорбция золотым сегментом, здоровье/макс. HP, пинг цели, предмет в руке, броня.
- **ClickGUI** — активный AC-профиль в сайдбаре, `Ctrl+F` — фокус на поиск.

## 2.0.4

- **AttackEffect** — убраны дубли срабатывания: дедупликация по цели (40 мс) в `CombatUtil` и `ClientPlayerInteractionManagerMixin`.
- **CustomSkin** — рабочий динамический скин через `letoware:custom_skin` без error-текстуры; исправлены вылеты при выборе скина (`SkinPreview`, проверка кэша, очистка при закрытии GUI, дебаунс `SkinPack`).
- **Emotes** — модель снова стоит вертикально.
- **HandGlow** — свечение привязано к руке и предмету в первом лице.
- **HitFX** — срабатывание по пакету урона с дедупликацией fallback-скана.
- **ShaderHUD** — усилены bloom и wash на панелях, карточках и HUD.
- **Wings** — крылья пересажены на верхнюю и нижнюю часть спины.
- **TriggerBot** — возврат спринта пакетом, сброс combo при приземлении/потере цели, release/re-press для 1.9, кулдаун из скорости атаки, LOS для `ThroughGrass`.
- **3D-модели оружия** — отдельные меши CS:GO AWP и SSG 08 (приклад, оптика, затвор, магазин, сошки, дульный тормоз), пересобранные ножи, выставленный трансформ RIFLE.
- **RGB-пикер** — палитра для всех `ColorSetting` и кастомного акцента тем: SV-квадрат, тон, R/G/B, hex, пресеты, живое применение.

## 2.0.3

- **Оптимизация рендера** — `EntityCache` (кэш сущностей на кадр), `Visibility` (кэш рейкастов), переписанный `Projection` (матрицы один раз на кадр), облегчённый `Render2D`, кэш траекторий `Predictions`/`Trajectories`, убран `String.format` из подписей. ESP, Chams, Nametags, Tracers, ItemESP, StorageESP, PlayerModel, Wings, HitFX, Capes и CombatUtil переведены на кэши.
- **AimAssist** — порт легит-ауры из mcgui: режимы Legit/Rage, плавное доведение мыши, FOV/дистанция, фильтры целей, человеческие задержки.
- **TriggerBot** — переписан по state-машине mcgui с сохранением старых путей LetoWare: задержки, шанс, фильтры, удержание цели.
- **Phase** — исправлен проход сквозь блоки, добавлен `BlockCollisionSpliteratorMixin`.
- **Parkour** — фикс ложного отказа: скан приземления больше не обрывается на первом столбце под собой, проверяет пол под всей ступнёй и ровность уровня.
- **3D-модели оружия** — собственный рендер в первом лице (`ModelMesh`, `WeaponModels`, `WeaponViewRenderer` + `HeldItemRendererMixin`): 23 ножа (включая CS:GO-пресеты Karambit, M9, Butterfly, Talon, Flip, Bowie, Huntsman, Gut, Falchion, Stiletto, Skeleton, Classic, Ursus, Nomad, Paracord, Survival), катана, тесак, кинжал, кукри, коса, клеймор; луки с живой тетивой и стрелой при натяжении; копья, глефы, алебарды; булавы; топоры. Анимации: idle-покачивание, наклон при спринте, дуга удара, натяжение лука, замах копья/булавы/топора.
- **MaceSkin** — новый модуль и вкладка Maces в Skins: Iron, Gold, Diamond, Netherite, Crystal, Void с 3D-моделью и иконкой.
- **CustomSkin** + `PlayerEntityRendererMixin` — кастомная модель/скин игрока в рантайме.
- **Accessories** — аксессуары на игроке: шляпы, очки, уши, шарф, рюкзак.
- **Новые визуалы** — `TargetESP`, `BlockESP`, `JumpCircles`, `AttackEffect`, `HandGlow`, `ViewModel`.
- **Skins** — пресеты теперь задают 3D-модели оружия; PNG-файлы в `skins/` остаются для иконок и 2D-пресетов (Custom).

## Возможности

| | |
|---|---|
| **Модули** | 148 в девяти категориях + 14 HUD-виджетов: Combat, Movement, Render, Skins, Player, World, Misc, Exploit, HUD |
| **ClickGUI** | жидкое стекло, открывается на `Right Shift`, поиск, избранное, привязки из чата |
| **HUD** | 14 виджетов на стеклянных панелях, перетаскивание мышью, раскладка сохраняется |
| **Темы** | 24 палитры, импорт/экспорт JSON и base64-кодом |
| **Скины** | 3D-модели ножей, луков, копий, булав и топоров с анимациями; щиты, тотемы, блоки и Custom-иконки |
| **Модель игрока** | CustomSkin (свой скин/модель), аксессуары, гало, орбиты, аура, крылья, питомцы, эмоции и корона |
| **Обходы** | пакетные режимы под Grim 2.3.44 / 2.3.60 / 2.3.65 / 2.3.71 / 2.3.73 в Velocity, NoSlow, Criticals, Speed |
| **Профили AC** | селектор только там, где он реально меняет цифры: aura, trigger, Velocity, Speed, Step, Strafe, FastLadder, LongJump, Spider, HitBox, Timer |
| **Навигация** | Waypoints + AutoWalk до точки, `.wp` команды, маркеры в мире |
| **Конфиги** | JSON с автосейвом, отдельный файл на каждый профиль |
| **Запуск** | Windows — один `LetoWareLoader.exe`, Linux — `LetoWare-2.0.8-Linux.tar.gz` с собственным лоадером |

## Скачать

Обе версии работают **без лицензии** — вход по нику, офлайн-аккаунт, никакого входа в Microsoft. Майнкрафт скачивается сам, если игры на машине нет.

**Windows** — один файл `LetoWareLoader.exe`, jar клиента 2.0.8 уже внутри.

1. Скачай `LetoWareLoader.exe` и запусти.
2. Впиши ник и ОЗУ (папку можно оставить как есть).
3. Нажми **LOAD LETOWARE**.

Лоадер сам скачивает JDK 21, Minecraft 1.21.11 (клиент, библиотеки, ассеты), Fabric Loader, Fabric API и кладёт `letoware-2.0.8.jar` в `mods`. Запуск идёт офлайн-сессией: ник из поля, `accessToken=0`, UUID считается из ника — как на пиратке. Дальше игра стартует сразу, без стороннего лаунчера.

**Linux** — один файл `LetoWare-2.0.8-Linux.tar.gz`.

```bash
tar -xzf LetoWare-2.0.8-Linux.tar.gz
cd LetoWare
./install-linux.sh                 # ник Player
./install-linux.sh --nick Steve    # свой ник
```

Никакого стороннего лаунчера: `install-linux.sh` это свой загрузчик на python3. Он сам находит папку с игрой (`~/.minecraft`, Prism/MultiMC инстансы, `MC_DIR`), а если игры нет — создаёт `~/.minecraft`. Дальше качает и ставит:

- приватный **Java 21** (Temurin JRE) — если на машине нет подходящей, кладёт в `<папка>/.letoware/jre`, системную не трогает;
- **Minecraft 1.21.11** напрямую с Mojang: клиентский jar, библиотеки, нативы, все ассеты;
- **Fabric Loader 0.20.1** и **Fabric API**;
- **`letoware-2.0.8.jar`** в `mods` (старые `letoware-*.jar` удаляются).

И сразу запускает игру офлайн-сессией: ник из `--nick`, `accessToken=0`, UUID из ника — как на пиратке, без входа в Microsoft. Повторный запуск ничего не качает заново.

```bash
./install-linux.sh --dir ~/mc       # своя папка с игрой
./install-linux.sh --no-launch      # только установить
./install-linux.sh --ram 4096       # максимум памяти, МиБ
```

## Установка вручную

1. Установи **Fabric Loader 0.20.1+** для Minecraft **1.21.11**.
2. Положи **Fabric API 0.141.6+1.21.11** и `letoware-2.0.8.jar` в `.minecraft/mods`.
3. Запусти профиль Fabric.

## Модули

| Категория | Кол-во | Что внутри |
|-----------|:------:|------------|
| **Combat** | 30 | KillAura, LegitAura, AimAssist, TriggerBot, Reach, HitBox, Velocity, AutoSwap, AutoCrystal, AutoTrap |
| **Movement** | 24 | Speed, Fly, ElytraFly, Parkour, LongJump, NoFall, Step, Scaffold, AutoWalk, AutoMLG |
| **Render** | 39 | ESP, Nametags, Chams, Tracers, TargetESP, BlockESP, BlockOutline, Crosshair, Zoom, Halo, TargetHUD, JumpCircles, AttackEffect |
| **Skins** | 8 | SwordSkin, SpearSkin, AxeSkin, MaceSkin, ShieldSkin, BowSkin, TotemSkin, BlockSkin |
| **Player** | 14 | AutoTool, AutoEat, AutoFish, ChestStealer, FastUse, FastPlace, MiddleClick, AutoLogin |
| **World** | 8 | Waypoints, AutoMinePlayer, SeedCracker, AutoFarm, AutoTunnel, Builder, Nuker, Ambience |
| **Misc** | 16 | Timer, AutoSign, AutoEnchant, LogoutSpots, KillSay, HighwayBuilder, BypassInfo, AutoSell |
| **Exploit** | 9 | Disabler, PacketFly, Phase, NoClip, FastMine, AntiHunger, NoKick, FakeLag, Blink |
| **HUD** | 14 | Watermark, ModuleList, TargetHUD, ArmorHUD, InventoryHUD, StaffList, Keystrokes, RadioHUD |

<details>
<summary><b>Полный список модулей</b></summary>

**Combat (30)**
`AimAssist` `AntiAim` `AntiBot` `AutoAnchor` `AutoArmor` `AutoCart` `AutoCity` `AutoCrystal` `AutoGapple` `AutoLog` `AutoMace` `AutoPot` `AutoSpear` `AutoSwap` `AutoSword` `AutoTotem` `AutoTrap` `AutoWeb` `Backtrack` `BowAimbot` `Criticals` `ElytraTarget` `HitBox` `HoleFiller` `KillAura` `LegitAura` `Reach` `Surround` `TriggerBot` `Velocity`

**Movement (24)**
`AirJump` `AutoMLG` `AutoWalk` `BoatFly` `ElytraBoost` `ElytraFly` `ElytraStep` `EntitySpeed` `FastLadder` `Fly` `InventoryMove` `Jesus` `LongJump` `NoFall` `NoSlow` `Parkour` `SafeWalk` `Scaffold` `Speed` `Spider` `Sprint` `Step` `Strafe` `TargetStrafe`

**Render (39)**
`Accessories` `AspectRatio` `AttackEffect` `BlockESP` `BlockOutline` `CameraTweaks` `Capes` `Chams` `ChinaHat` `Crosshair` `CustomSkin` `CustomSky` `ESP` `Emotes` `FreeCam` `Fullbright` `Halo` `HandGlow` `HitFX` `HoleESP` `ItemESP` `JumpCircles` `JumpFX` `KillEffects` `Nametags` `NoRender` `Pets` `PlayerModel` `Predictions` `ShaderHUD` `StorageESP` `TargetESP` `Tracers` `Trail` `Trajectories` `ViewModel` `Wings` `XRay` `Zoom`

**Skins (8)**
`AxeSkin` `BlockSkin` `BowSkin` `MaceSkin` `ShieldSkin` `SpearSkin` `SwordSkin` `TotemSkin`

**Player (14)**
`AntiAFK` `AutoEat` `AutoFish` `AutoLogin` `AutoReconnect` `AutoRespawn` `AutoTool` `ChestStealer` `FastBreak` `FastPlace` `FastUse` `MiddleClick` `NoHurtCam` `NoRotate`

**World (8)**
`Ambience` `AutoFarm` `AutoMinePlayer` `AutoTunnel` `Builder` `Nuker` `SeedCracker` `Waypoints`

**Misc (16)**
`Achievements` `AntiCrash` `AutoEnchant` `AutoSell` `AutoSign` `BypassInfo` `DiscordRPC` `FakePlayer` `HighwayBuilder` `KillSay` `LogoutSpots` `NameProtect` `PingSpoof` `Radio` `Spammer` `Timer`

**Exploit (9)**
`AntiHunger` `Blink` `Disabler` `FakeLag` `FastMine` `NoClip` `NoKick` `PacketFly` `Phase`

**HUD (14)**
`ArmorHUD` `CooldownList` `EffectList` `InfoHUD` `InventoryHUD` `KeybindList` `Keystrokes` `ModuleList` `PopCounterHUD` `RadioHUD` `ScoreboardHUD` `StaffList` `TargetHUD` `Watermark`

</details>

## Скины

Вкладка **Skins** в ClickGUI — восемь модулей. Для оружия пресеты задают полноценные 3D-модели, которые рисуются в первом лице поверх ванильного рендера; для остальных предметов — текстуры и иконки.

| Модуль | Что меняет | Пресеты |
|--------|------------|---------|
| `SwordSkin` | 3D-модель любого меча/ножа | Karambit, M9, Butterfly, Talon, Flip, Bowie, Huntsman, Gut, Falchion, Stiletto, Skeleton, Classic, Ursus, Nomad, Paracord, Survival, Katana, Cleaver, Dagger, Kukri, Scythe, Claymore, Custom |
| `SpearSkin` | 3D-модель копий | копьё, пика, глефа, алебарда, Golden + Custom |
| `AxeSkin` | 3D-модель топоров | Iron, Broad, Bearded, Battle, Crystal + Custom |
| `MaceSkin` | 3D-модель булавы | Iron, Gold, Diamond, Netherite, Crystal, Void |
| `ShieldSkin` | плиту щита | пресеты + Custom |
| `BowSkin` | 3D-модель лука и живую тетиву | AWP, Scout, Longbow, Recurve, Shortbow, Custom |
| `TotemSkin` | тотем | Gold, Custom |
| `BlockSkin` | палитру блоков | свои цвета/текстуры |

Луки, копья, булавы и топоры анимированы: покачивание в покое, наклон при спринте, дуга удара, натяжение тетивы со стрелой, замах копья/булавы/топора.

Своя картинка: положи PNG в папку `skins/` рядом с конфигами и выбери **Custom**.

```
.minecraft/LetoWare/skins/sword.png    иконка/2D для Custom
.minecraft/LetoWare/skins/bow.png      иконка/2D для Custom
.minecraft/LetoWare/skins/totem.png    тотем
```

При ручной установке папка лежит в `config/letoware/skins/`. Прозрачный фон работает, неквадратные картинки обрезаются по центру. Для иконок и 2D-пресетов клиент собирает ресурспак `resourcepacks/LetoWareSkins`, ставит его первым в списке и перезагружает ресурсы при смене скина. 3D-модели оружия рендерятся собственным кодом клиента и ресурспака не требуют.

## Управление

| Действие | Клавиша |
|----------|---------|
| Открыть ClickGUI | `Right Shift` |
| Закрыть GUI | `Esc` |
| Привязать модуль | `Bind` в настройках модуля |
| Избранное | `Favourites` в ClickGUI |
| Редактор HUD | `.hud` или `Edit HUD` в GUI |

Привязки и HUD-редактор работают через чат: нажать `T`, ввести команду. Перетаскивание виджетов — только при открытом чате, иначе клик уходит в игру.

## Команды

| Команда | Назначение |
|---------|------------|
| `.help` | список команд |
| `.toggle <module>` | включить или выключить модуль |
| `.bind <module> <key>` | привязать модуль к клавише |
| `.config <name\|list\|save\|load>` | конфиги |
| `.theme <name\|list\|next>` | переключение тем |
| `.theme export\|code\|import\|save\|load` | экспорт/импорт темы (файл или base64-код) |
| `.sky reload` | перечитать PNG-куб CustomSky |
| `.wp add\|remove\|list\|goto\|off\|clear` | вейпоинты и навигация AutoWalk |
| `.seed info\|here\|export\|solve\|clear` | наблюдения SeedCracker, экспорт, солвер |
| `.hud` | редактор HUD |
| `.friend <add\|remove> <name>` | друзья |
| `.panic` | выключить всё |
| `.vclip <blocks>` | вертикальный телепорт |
| `.reload` | перечитать конфиг |

## Файлы

```
.minecraft/
├── mods/
│   └── letoware-2.0.8.jar
├── config/letoware/
│   ├── configs/<name>.json     модули, бинды, настройки, HUD
│   ├── themes/                 свои темы JSON
│   ├── waypoints.json          точки Waypoints
│   ├── customsky/              свой PNG-куб неба
│   ├── auth.txt                пароль AutoLogin
│   ├── friends.txt             друзья
│   └── skins/                  sword.png, bow.png, totem.png
└── LetoWare/                   установка лоадера
    ├── game/                   изолированный запуск
    ├── configs/
    ├── natives/
    └── jre/
```

## Сборка

Нужен **JDK 21** и **.NET Framework 4.x** — его `csc.exe` уже есть в Windows. Gradle идёт через wrapper.

```powershell
# только мод
.\gradlew.bat build
# jar: build\libs\letoware-2.0.8.jar
```

Полная сборка — мод, лоадер и свежий exe в корне:

```powershell
.\build-deploy.ps1
```

С флагом `-Deploy` скрипт дополнительно раскладывает jar по найденным установкам Minecraft:

```powershell
.\build-deploy.ps1 -Deploy
```

`build.ps1` — короткая сборка мода: ищет `JAVA_HOME` или локальный `jdk\`, запускает `gradle build` и обновляет payload лоадера. На Linux exe кросс-собирается `./build-loader-linux.sh` (.NET SDK 8+).

## Структура репозитория

```
LetoWare/
├── LetoWareLoader.exe          готовый лоадер, jar 2.0.8 вшит внутрь
├── assets/logo.svg             логотип
├── build.gradle                Gradle + Loom 1.19.6
├── gradle.properties           версии MC / yarn / loader / API
├── build.ps1                   сборка мода
├── build-deploy.ps1            мод + лоадер + раскладка
├── build-loader-linux.sh       кросс-сборка exe на Linux
├── letoware.py                 Linux-лоадер: скачивание, установка, запуск
├── install-linux.sh            точка входа Linux-лоадера
├── src/main/java/com/leto/ware/
│   ├── LetoWare.java           entrypoint
│   ├── module/                 Module, ModuleManager, Category
│   ├── setting/                Bool, Number, Enum, Multi, Key, Color, String
│   ├── modules/                combat, movement, render, player, world, misc, exploit, skins
│   ├── hud/                    14 виджетов + HudManager
│   ├── gui/                    ClickGUI, HudEditor
│   ├── render/                 Render2D, Render3D, Projection
│   ├── config/                 JSON-конфиги, автосейв
│   ├── theme/                  24 палитры, импорт/экспорт
│   ├── util/                   Rotations, Packets, Blocks, SmoothAim, Timer, SkinPack, WaypointManager
│   └── mixin/                  30 миксинов
├── src/main/resources/         fabric.mod.json, leto.mixins.json
└── Loader/                     WinForms-лоадер: LoaderForm.cs, Launcher.cs
```

## Технические детали

- **Проекция.** ESP и Nametags берут реальную FOV кадра из `GameRenderer`, а не считают её на глаз — рамки не расходятся с моделью при смене FOV и зума. `AspectRatio` масштабирует клип-пространство по X и ту же поправку отдаёт в `Projection`.
- **ShaderHUD.** Никаких render target-ов и шейдерных проходов: bloom — стопка акцентных слоёв, выходящих за край панели на несколько пикселей, wash — вертикальный градиент внутри листа. Всё это 2D-заливки, совместимые с Sodium.
- **KillEffects.** Триггер — пакет `EntityStatus` (status 3, смерть) на `ClientPlayNetworkHandler` плюс проверка недавней собственной атаки, поэтому эффект не зависит от опроса здоровья и срабатывает на серверах с кастомным уроном.
- **Waypoints/AutoWalk.** Точки хранятся в `waypoints.json`; AutoWalk рулит в `onInput`, а не в тике — вектор движения потребляется тем же тиком, доворот идёт первым, затем вектор ставится в «вперёд». Прыжок через препятствие по флагу коллизии, остановка у больших обрывов и лавы.
- **SeedCracker.** В одиночке читает сид встроенного сервера напрямую; в мультиплеере копит наблюдения и отдаёт их в реестр солверов. Решение сида по наблюдениям — отдельный слот `solve` в интерфейсе.
- **Phase 1.21.11.** Sneak-гейт включён по умолчанию, требуется стена, один клип на нажатие, отправка трёх пакетов в порядке from → to → to.
- **NoRender.** Туман — через `EnvironmentAttributeInterpolator.get` (три визуальных атрибута тумана); огонь/вода/тотем — через `InGameOverlayRendererMixin`; частицы — через `ParticleManagerMixin`; броня/здоровье/еда — через инъекции в `InGameHud`; hurtCam — в `GameRendererMixin.tiltViewWhenHurt`. Pumpkin удалён: в 1.21.11 отдельного оверлея тыквы нет.
- **Reach/HitBox.** Reach читает `getAttackRange()` и `hitboxMargin()` компонента атаки; KillAura берёт минимум из диапазона ауры, Reach и серверного reach; HitBox ограничивает расширение маргином компонента.
- **DiscordRPC.** Пайп Discord пишет ровно один поток и только пишет. `RandomAccessFile` держит один указатель и синхронизирует чтение и запись на объекте: блокирующий `readFully` в прошлой версии держал монитор и вешал и обновление карточки, и выход из игры.
- **Скины.** Ресурспак собирается на лету и применяется только в момент смены скина; первый запуск ждёт прогрузки мира, чтобы перезагрузка ресурсов не наложилась на генерацию спавна.
- **SafeWalk** не включает sneak — движение ограничивается по краю блока, камера и поза остаются обычными.
- **Миксины.** `leto.mixins.json` объявляет 26 клиентских миксинов; новые точки вмешательства ставятся с `require = 1`, чтобы несовпадение сигнатуры падало сразу, а не молча.
- **Конфиги.** JSON с автосейвом и записью при выходе; загрузка устойчива к отсутствующим полям и старым конфигам.

---

<div align="center">
  <sub>Сделано для себя. Распространение бинарника — только с разрешения автора.</sub><br><br>
  <a href="https://t.me/horuqe">Telegram</a>
</div>
