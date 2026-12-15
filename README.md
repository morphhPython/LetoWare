<div align="center">
  <img src="assets/logo.svg" alt="LetoWare" width="128" height="128">

  <h1>LetoWare</h1>

  <p>Клиент для Minecraft 1.21.11 на Fabric.<br>
  146 модулей, HUD-редактор, скины предметов и один лоадер.</p>

  <p>
    <img src="https://img.shields.io/badge/Minecraft-1.21.11-3C8527?style=for-the-badge&logo=minecraft&logoColor=white" alt="Minecraft 1.21.11">
    <img src="https://img.shields.io/badge/Fabric-0.20.1-DBB69B?style=for-the-badge" alt="Fabric Loader 0.20.1">
    <img src="https://img.shields.io/badge/Java-21-E76F00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21">
    <img src="https://img.shields.io/badge/version-2.0.2-2FD97A?style=for-the-badge" alt="2.0.2">
    <img src="https://img.shields.io/badge/license-All%20Rights%20Reserved-B0413E?style=for-the-badge" alt="All Rights Reserved">
  </p>

  <p>
    <a href="https://github.com/morphhPython/LetoWare/releases/latest"><img src="https://img.shields.io/badge/Скачать-LetoWareLoader.exe-2FD97A?style=for-the-badge&logo=windows&logoColor=white" alt="Скачать LetoWareLoader.exe"></a>
    <a href="https://t.me/horuqe"><img src="https://img.shields.io/badge/Telegram-@horuqe-26A5E4?style=for-the-badge&logo=telegram&logoColor=white" alt="Telegram"></a>
  </p>
</div>

---

## Что нового в 2.0.2

- **AutoMace** переписан: слэм проходит. Удар идёт только при падении больше 1.5 блока (порог `MaceItem`), при полной зарядке атаки 0.6, в пределах серверного reach из профиля и с ротацией, которая реально пересекает серверный хитбокс. Ветер кидается через sequenced `interactItem`, один раз за прыжок, после плавного доворота вниз. Слот возвращается на земле, при потере цели и при выключении.
- **ShieldBreaker** — настройка в KillAura: если цель держит блок щитом, аура меняет слот на лучший топор (незерит → дерево), бьёт по кулдауну и возвращает исходный слот.
- **AutoCart** — новая боевая автоматика на TNT-вагонетке: активатор-рельс на твёрдый блок, вагонетка, редстоун-блок рядом с рельсом. Запитанный активатор-рельс сам запускает фитиль на сервере; простая атака по стоящей вагонетке, как известно, только выбивает предмет.
- **Parkour** — прыжок на краю только если впереди есть куда приземлиться: опора в пределах `Max drop`, два блока запаса над головой, проверка обеих половин следа.
- **Predictions** — траектории уже летящих снарядов: своя скорость и гравитация по типу (стрелы/трезубцы, брошенные предметы, фаерболы), рейкаст по блокам и по хитбоксам сущностей, маркер и рамка в точке попадания.
- **AutoSign** — заполняет табличку при открытии экрана редактирования: строки в настройке, разделитель `\n` или `|`, обрезка по 15 символов.
- **AutoEnchant** — выбранные зачарования списком в настройке. Точильный камень снимает всё лишнее, наковальня ставит книги на нужные id, лишний опыт не тратится.
- **FastUse** — только пузырьки опыта: авто-бросок по `interactItem`, смена слота и возврат, другие предметы не трогает.
- **ChatWaypoint** — `.wp share <имя>` копирует токен в буфер. Кто вставит его в чат, получает точку автоматически: токен декодируется в `ChatHudMixin`, в чат уходит короткая строка подтверждения. Общие точки помечаются `[shared]` и видны только в своём измерении.
- **LogoutSpots** — призраки вышедших игроков: бокс, ник, hp, броня, последний предмет в руке и время выхода. Выход определяется по пропаже из tab-листа, а не по выгрузке сущности, поэтому игрок, ушедший за прогрузку, точку не создаёт. Вернулся — маркер исчезает.
- **KillSay** — сообщение в чат после килла. Шаблон в настройке, `{name}` подставляет ник, `{kills}` счётчик, `|` разделяет варианты, которые выбираются случайно. Триггер — тот же пакет смерти, что у KillEffects, с окном 4 секунды после своей атаки.
- **HighwayBuilder** — прямой тоннель по направлению взгляда: поворачиваешь сам, скрипт не крутит. Ширина/высота, пол и стены по id блока из хотбара, автопрогулка вперёд. Если влетел в стену — пробивает её и продолжает highway с того же места.
- **ClickGUI** — строковые настройки теперь редактируются прямо в карточке модуля.

## Возможности

| | |
|---|---|
| **Модули** | 146 в девяти категориях: Combat, Movement, Render, Skins, Player, World, Misc, Exploit, HUD |
| **ClickGUI** | жидкое стекло, открывается на `Right Shift`, поиск, избранное, привязки из чата |
| **HUD** | 14 виджетов на стеклянных панелях, перетаскивание мышью, раскладка сохраняется |
| **Темы** | 24 палитры, импорт/экспорт JSON и base64-кодом |
| **Скины** | мечи, копья, топоры, щиты, луки, тотемы и блоки — пресеты или своя картинка |
| **Модель игрока** | гало, орбиты, аура, крылья, питомцы, эмоции и корона над игроками |
| **Обходы** | пакетные режимы под Grim 2.3.44 / 2.3.60 / 2.3.65 / 2.3.71 / 2.3.73 в Velocity, NoSlow, Criticals, Speed |
| **Профили AC** | селектор только там, где он реально меняет цифры: aura, trigger, Velocity, Speed, Step, Strafe, FastLadder, LongJump, Spider, HitBox, Timer |
| **Навигация** | Waypoints + AutoWalk до точки, `.wp` команды, маркеры в мире |
| **Конфиги** | JSON с автосейвом, отдельный файл на каждый профиль |
| **Запуск** | Windows — один `LetoWareLoader.exe`, Linux — `LetoWare-2.0.2-Linux.tar.gz` с собственным лоадером |

## Скачать

Обе версии работают **без лицензии** — вход по нику, офлайн-аккаунт, никакого входа в Microsoft. Майнкрафт скачивается сам, если игры на машине нет.

**Windows** — один файл `LetoWareLoader.exe`, jar клиента 2.0.2 уже внутри.

1. Скачай `LetoWareLoader.exe` и запусти.
2. Впиши ник и ОЗУ (папку можно оставить как есть).
3. Нажми **LOAD LETOWARE**.

Лоадер сам скачивает JDK 21, Minecraft 1.21.11 (клиент, библиотеки, ассеты), Fabric Loader, Fabric API и кладёт `letoware-2.0.2.jar` в `mods`. Запуск идёт офлайн-сессией: ник из поля, `accessToken=0`, UUID считается из ника — как на пиратке. Дальше игра стартует сразу, без стороннего лаунчера.

**Linux** — один файл `LetoWare-2.0.2-Linux.tar.gz`.

```bash
tar -xzf LetoWare-2.0.2-Linux.tar.gz
cd LetoWare
./install-linux.sh                 # ник Player
./install-linux.sh --nick Steve    # свой ник
```

Никакого стороннего лаунчера: `install-linux.sh` это свой загрузчик на python3. Он сам находит папку с игрой (`~/.minecraft`, Prism/MultiMC инстансы, `MC_DIR`), а если игры нет — создаёт `~/.minecraft`. Дальше качает и ставит:

- приватный **Java 21** (Temurin JRE) — если на машине нет подходящей, кладёт в `<папка>/.letoware/jre`, системную не трогает;
- **Minecraft 1.21.11** напрямую с Mojang: клиентский jar, библиотеки, нативы, все ассеты;
- **Fabric Loader 0.20.1** и **Fabric API**;
- **`letoware-2.0.2.jar`** в `mods` (старые `letoware-*.jar` удаляются).

И сразу запускает игру офлайн-сессией: ник из `--nick`, `accessToken=0`, UUID из ника — как на пиратке, без входа в Microsoft. Повторный запуск ничего не качает заново.

```bash
./install-linux.sh --dir ~/mc       # своя папка с игрой
./install-linux.sh --no-launch      # только установить
./install-linux.sh --ram 4096       # максимум памяти, МиБ
```

## Установка вручную

1. Установи **Fabric Loader 0.20.1+** для Minecraft **1.21.11**.
2. Положи **Fabric API 0.141.6+1.21.11** и `letoware-2.0.2.jar` в `.minecraft/mods`.
3. Запусти профиль Fabric.

## Модули

| Категория | Кол-во | Что внутри |
|-----------|:------:|------------|
| **Combat** | 27 | KillAura, LegitAura, TriggerBot, Reach, HitBox, Velocity, AntiAim, AutoCrystal, AutoTrap, Surround |
| **Movement** | 22 | Speed, Fly, ElytraFly, ElytraBoost, ElytraStep, BoatFly, EntitySpeed, AutoWalk, NoFall, Step |
| **Render** | 26 | ShaderHUD, KillEffects, ESP, Nametags, Chams, XRay, Trail, Capes, CustomSky, NoRender |
| **Skins** | 7 | SwordSkin, SpearSkin, AxeSkin, ShieldSkin, BowSkin, TotemSkin, BlockSkin |
| **Player** | 13 | AutoTotem, AutoArmor, AutoEat, AutoTool, AutoLogin, ChestStealer, FastPlace |
| **World** | 8 | Waypoints, AutoMinePlayer, SeedCracker, AutoFarm, AutoTunnel, Builder, Nuker |
| **Misc** | 11 | DiscordRPC, Timer, Blink, FakeLag, PingSpoof, AntiCrash, Radio, Spammer |
| **Exploit** | 9 | Disabler, PacketFly, Phase, NoClip, FastMine, AntiHunger, NoKick |
| **HUD** | 14 | Watermark, ModuleList, TargetHUD, ArmorHUD, InventoryHUD, StaffList, Keystrokes, RadioHUD |

<details>
<summary><b>Полный список модулей</b></summary>

**Combat (27)**
`AntiAim` `AntiBot` `AutoAnchor` `AutoArmor` `AutoCity` `AutoCrystal` `AutoGapple` `AutoLog` `AutoMace` `AutoPot` `AutoSpear` `AutoSword` `AutoTotem` `AutoTrap` `AutoWeb` `Backtrack` `BowAimbot` `Criticals` `ElytraTarget` `HitBox` `HoleFiller` `KillAura` `LegitAura` `Reach` `Surround` `TriggerBot` `Velocity`

**Movement (22)**
`AirJump` `AutoWalk` `BoatFly` `ElytraBoost` `ElytraFly` `ElytraStep` `EntitySpeed` `FastLadder` `Fly` `InventoryMove` `Jesus` `LongJump` `NoFall` `NoSlow` `SafeWalk` `Scaffold` `Speed` `Spider` `Sprint` `Step` `Strafe` `TargetStrafe`

**Render (26)**
`AspectRatio` `CameraTweaks` `Capes` `Chams` `ChinaHat` `CustomSky` `ESP` `Emotes` `FreeCam` `Fullbright` `HitFX` `HoleESP` `ItemESP` `JumpFX` `KillEffects` `Nametags` `NoRender` `Pets` `PlayerModel` `ShaderHUD` `StorageESP` `Tracers` `Trail` `Trajectories` `Wings` `XRay`

**Skins (7)**
`AxeSkin` `BlockSkin` `BowSkin` `ShieldSkin` `SpearSkin` `SwordSkin` `TotemSkin`

**Player (13)**
`AntiAFK` `AutoEat` `AutoFish` `AutoLogin` `AutoReconnect` `AutoRespawn` `AutoTool` `ChestStealer` `FastBreak` `FastPlace` `MiddleClick` `NoHurtCam` `NoRotate`

**World (8)**
`Ambience` `AutoFarm` `AutoMinePlayer` `AutoTunnel` `Builder` `Nuker` `SeedCracker` `Waypoints`

**Misc (11)**
`Achievements` `AntiCrash` `AutoSell` `Bypass` `DiscordRPC` `FakePlayer` `NameProtect` `PingSpoof` `Radio` `Spammer` `Timer`

**Exploit (9)**
`AntiHunger` `Blink` `Disabler` `FakeLag` `FastMine` `NoClip` `NoKick` `PacketFly` `Phase`

**HUD (14)**
`ArmorHUD` `CooldownList` `EffectList` `InfoHUD` `InventoryHUD` `KeybindList` `Keystrokes` `ModuleList` `PopCounterHUD` `RadioHUD` `ScoreboardHUD` `StaffList` `TargetHUD` `Watermark`

</details>

## Скины

Вкладка **Skins** в ClickGUI — семь модулей, у каждого свой выбор.

| Модуль | Что меняет | Пресеты |
|--------|------------|---------|
| `SwordSkin` | текстуру любого меча | Karambit, M9, Butterfly, Talon, Flip, Bowie, Custom |
| `SpearSkin` | копья | пресеты + Custom |
| `AxeSkin` | топоры | пресеты + Custom |
| `ShieldSkin` | плиту щита | пресеты + Custom |
| `BowSkin` | лук и все три кадра натяжения | AWP, Scout, Custom |
| `TotemSkin` | тотем | Gold, Custom |
| `BlockSkin` | палитру блоков | свои цвета/текстуры |

Своя картинка: положи PNG в папку `skins/` рядом с конфигами и выбери **Custom**.

```
.minecraft/LetoWare/skins/sword.png    все мечи
.minecraft/LetoWare/skins/bow.png      лук
.minecraft/LetoWare/skins/totem.png    тотем
```

При ручной установке папка лежит в `config/letoware/skins/`. Прозрачный фон работает, неквадратные картинки обрезаются по центру. Клиент собирает из них ресурспак `resourcepacks/LetoWareSkins`, ставит его первым в списке и перезагружает ресурсы при смене скина. Геометрия предметов остаётся ванильной — меняется только текстура, поэтому сервер ничего не замечает.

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
│   └── letoware-2.0.2.jar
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
# jar: build\libs\letoware-2.0.2.jar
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
├── LetoWareLoader.exe          готовый лоадер, jar 2.0.2 вшит внутрь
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
│   └── mixin/                  26 миксинов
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
