<div align="center">
  <img src="assets/logo.svg" alt="LetoWare" width="128" height="128">

  <h1>LetoWare</h1>

  <p>Клиент для Minecraft 1.21.11 на Fabric.<br>
  111 модулей, HUD-редактор, скины предметов и один лоадер.</p>

  <p>
    <img src="https://img.shields.io/badge/Minecraft-1.21.11-3C8527?style=for-the-badge&logo=minecraft&logoColor=white" alt="Minecraft 1.21.11">
    <img src="https://img.shields.io/badge/Fabric-0.20.1-DBB69B?style=for-the-badge" alt="Fabric Loader 0.20.1">
    <img src="https://img.shields.io/badge/Java-21-E76F00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21">
    <img src="https://img.shields.io/badge/version-2.0.0-2FD97A?style=for-the-badge" alt="2.0.0">
    <img src="https://img.shields.io/badge/license-All%20Rights%20Reserved-B0413E?style=for-the-badge" alt="All Rights Reserved">
  </p>

  <p>
    <a href="https://github.com/morphhPython/LetoWare/releases/latest"><img src="https://img.shields.io/badge/Скачать-LetoWareLoader.exe-2FD97A?style=for-the-badge&logo=windows&logoColor=white" alt="Скачать LetoWareLoader.exe"></a>
    <a href="https://t.me/horuqe"><img src="https://img.shields.io/badge/Telegram-@horuqe-26A5E4?style=for-the-badge&logo=telegram&logoColor=white" alt="Telegram"></a>
  </p>
</div>

---

## Возможности

| | |
|---|---|
| **Модули** | 111 в девяти категориях: Combat, Movement, Render, Skins, Player, World, Misc, Exploit, HUD |
| **ClickGUI** | жидкое стекло, открывается на `Right Shift`, поиск, избранное, привязки из чата |
| **HUD** | 13 виджетов на стеклянных панелях, перетаскивание мышью, раскладка сохраняется |
| **Темы** | 24 палитры с собственным акцентом |
| **Скины** | мечи, луки, тотемы и блоки — пресеты или своя картинка |
| **Модель игрока** | гало, орбиты, аура и корона над игроками |
| **Обходы** | пакетные режимы под Grim 2.3.44 / 2.3.60 / 2.3.65 / 2.3.71 / 2.3.73 в Velocity, NoSlow, Criticals, Speed |
| **Профили AC** | селектор только там, где он реально меняет цифры: aura, trigger, Velocity, Speed, Step, Strafe, FastLadder, LongJump, Spider, HitBox, Timer |
| **Конфиги** | JSON с автосейвом, отдельный файл на каждый профиль |
| **Запуск** | один `LetoWareLoader.exe`, jar вшит внутрь |

## Скачать

Обе версии работают **без лицензии** — вход по нику, офлайн-аккаунт, никакого входа в Microsoft. Майнкрафт скачивается сам, если игры на машине нет.

**Windows** — один файл `LetoWareLoader.exe`, jar клиента 2.0.0 уже внутри.

1. Скачай `LetoWareLoader.exe` и запусти.
2. Впиши ник и ОЗУ (папку можно оставить как есть).
3. Нажми **LOAD LETOWARE**.

Лоадер сам скачивает JDK 21, Minecraft 1.21.11 (клиент, библиотеки, ассеты), Fabric Loader, Fabric API и кладёт `letoware-2.0.0.jar` в `mods`. Запуск идёт офлайн-сессией: ник из поля, `accessToken=0`, UUID считается из ника — как на пиратке. Дальше игра стартует сразу, без стороннего лаунчера.

**Linux** — один файл `LetoWare-2.0.0-Linux.tar.gz`.

```bash
tar -xzf LetoWare-2.0.0-Linux.tar.gz
cd LetoWare
./install-linux.sh                 # ник Player
./install-linux.sh --nick Steve    # свой ник
```

Никакого стороннего лаунчера: `install-linux.sh` это свой загрузчик на python3. Он сам находит папку с игрой (`~/.minecraft`, Prism/MultiMC инстансы, `MC_DIR`), а если игры нет — создаёт `~/.minecraft`. Дальше качает и ставит:

- приватный **Java 21** (Temurin JRE) — если на машине нет подходящей, кладёт в `<папка>/.letoware/jre`, системную не трогает;
- **Minecraft 1.21.11** напрямую с Mojang: клиентский jar, библиотеки, нативы, все ассеты;
- **Fabric Loader 0.20.1** и **Fabric API**;
- **`letoware-2.0.0.jar`** в `mods` (старые `letoware-*.jar` удаляются).

И сразу запускает игру офлайн-сессией: ник из `--nick`, `accessToken=0`, UUID из ника — как на пиратке, без входа в Microsoft. Повторный запуск ничего не качает заново.

```bash
./install-linux.sh --dir ~/mc       # своя папка с игрой
./install-linux.sh --no-launch      # только установить
./install-linux.sh --ram 4096       # максимум памяти, МиБ
```

## Установка вручную

1. Установи **Fabric Loader 0.20.1+** для Minecraft **1.21.11**.
2. Положи **Fabric API 0.141.6+1.21.11** и `letoware-2.0.0.jar` в `.minecraft/mods`.
3. Запусти профиль Fabric.

## Модули

| Категория | Кол-во | Что внутри |
|-----------|:------:|------------|
| **Combat** | 25 | KillAura, LegitAura, TriggerBot, Reach, Velocity, AutoCrystal, AutoTrap, Surround, Criticals |
| **Movement** | 16 | Speed, Fly, ElytraFly, NoFall, SafeWalk, Scaffold, Step, LongJump, Strafe |
| **Render** | 16 | ESP, Nametags, Chams, XRay, Tracers, HoleESP, Trajectories, AspectRatio, FreeCam |
| **Skins** | 3 | SwordSkin, BowSkin, TotemSkin |
| **Player** | 13 | AutoTotem, AutoArmor, AutoEat, AutoTool, AutoLogin, ChestStealer, FastPlace |
| **World** | 5 | AutoFarm, AutoTunnel, Builder, Nuker, Ambience |
| **Misc** | 11 | DiscordRPC, Timer, Blink, FakeLag, PingSpoof, AntiCrash, Radio, Spammer |
| **Exploit** | 9 | Disabler, PacketFly, Phase, NoClip, FastMine, AntiHunger, NoKick |
| **HUD** | 13 | Watermark, ModuleList, TargetHUD, ArmorHUD, InventoryHUD, StaffList, RadioHUD |

<details>
<summary><b>Полный список модулей</b></summary>

**Combat (25)**
`AntiBot` `AutoAnchor` `AutoArmor` `AutoCity` `AutoCrystal` `AutoGapple` `AutoLog` `AutoMace` `AutoPot` `AutoSword` `AutoTotem` `AutoTrap` `AutoWeb` `Backtrack` `BowAimbot` `Criticals` `HitBox` `HoleFiller` `KillAura` `LegitAura` `Reach` `Surround` `TargetStrafe` `TriggerBot` `Velocity`

**Movement (16)**
`AirJump` `ElytraFly` `FastLadder` `Fly` `InventoryMove` `Jesus` `LongJump` `NoFall` `NoSlow` `SafeWalk` `Scaffold` `Speed` `Spider` `Sprint` `Step` `Strafe`

**Render (16)**
`AspectRatio` `CameraTweaks` `Chams` `ChinaHat` `ESP` `FreeCam` `Fullbright` `HoleESP` `ItemESP` `Nametags` `NoRender` `StorageESP` `Tracers` `Trail` `Trajectories` `XRay`

**Skins (3)**
`BowSkin` `SwordSkin` `TotemSkin`

**Player (13)**
`AntiAFK` `AutoEat` `AutoFish` `AutoLogin` `AutoReconnect` `AutoRespawn` `AutoTool` `ChestStealer` `FastBreak` `FastPlace` `MiddleClick` `NoHurtCam` `NoRotate`

**World (5)**
`Ambience` `AutoFarm` `AutoTunnel` `Builder` `Nuker`

**Misc (11)**
`Achievements` `AntiCrash` `AutoSell` `Bypass` `DiscordRPC` `FakePlayer` `NameProtect` `PingSpoof` `Radio` `Spammer` `Timer`

**Exploit (9)**
`AntiHunger` `Blink` `Disabler` `FakeLag` `FastMine` `NoClip` `NoKick` `PacketFly` `Phase`

**HUD (13)**
`ArmorHUD` `CooldownList` `EffectList` `InfoHUD` `InventoryHUD` `KeybindList` `ModuleList` `PopCounterHUD` `RadioHUD` `ScoreboardHUD` `StaffList` `TargetHUD` `Watermark`

</details>

## Скины

Вкладка **Skins** в ClickGUI — три модуля, у каждого свой выбор.

| Модуль | Что меняет | Пресеты |
|--------|------------|---------|
| `SwordSkin` | текстуру любого меча | Karambit, M9, Butterfly, Talon, Flip, Bowie, Custom |
| `BowSkin` | лук и все три кадра натяжения | AWP, Scout, Custom |
| `TotemSkin` | тотем | Gold, Custom |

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
| `.theme <name\|list\|next>` | темы |
| `.hud` | редактор HUD |
| `.friend <add\|remove> <name>` | друзья |
| `.panic` | выключить всё |
| `.vclip <blocks>` | вертикальный телепорт |
| `.reload` | перечитать конфиг |

## Файлы

```
.minecraft/
├── mods/
│   └── letoware-2.0.0.jar
├── config/letoware/
│   ├── configs/<name>.json     модули, бинды, настройки, HUD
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
# jar: build\libs\letoware-2.0.0.jar
```

Полная сборка — мод, лоадер и свежий exe в корне:

```powershell
.\build-deploy.ps1
```

С флагом `-Deploy` скрипт дополнительно раскладывает jar по найденным установкам Minecraft:

```powershell
.\build-deploy.ps1 -Deploy
```

`build.ps1` — короткая сборка мода: ищет `JAVA_HOME` или локальный `jdk\`, запускает `gradle build` и обновляет payload лоадера.

## Структура репозитория

```
LetoWare/
├── LetoWareLoader.exe          готовый лоадер, jar вшит внутрь
├── assets/logo.svg             логотип
├── build.gradle                Gradle + Loom 1.19.6
├── gradle.properties           версии MC / yarn / loader / API
├── build.ps1                   сборка мода
├── build-deploy.ps1            мод + лоадер + раскладка
├── src/main/java/com/leto/ware/
│   ├── LetoWare.java           entrypoint
│   ├── module/                 Module, ModuleManager, Category
│   ├── setting/                Bool, Number, Enum, Multi, Key, Color, String
│   ├── modules/                combat, movement, render, player, world, misc, exploit, skins
│   ├── hud/                    13 виджетов + HudManager
│   ├── gui/                    ClickGUI, HudEditor
│   ├── render/                 Render2D, Render3D, Projection
│   ├── config/                 JSON-конфиги, автосейв
│   ├── theme/                  10 палитр
│   ├── util/                   Rotations, Packets, Blocks, SmoothAim, Timer, SkinPack
│   └── mixin/                  24 миксина
├── src/main/resources/         fabric.mod.json, leto.mixins.json
└── Loader/                     WinForms-лоадер: LoaderForm.cs, Launcher.cs
```

## Технические детали

- **Проекция.** ESP и Nametags берут реальную FOV кадра из `GameRenderer`, а не считают её на глаз — рамки не расходятся с моделью при смене FOV и зума. `AspectRatio` масштабирует клип-пространство по X и ту же поправку отдаёт в `Projection`.
- **DiscordRPC.** Пайп Discord пишет ровно один поток и только пишет. `RandomAccessFile` держит один указатель и синхронизирует чтение и запись на объекте: блокирующий `readFully` в прошлой версии держал монитор и вешал и обновление карточки, и выход из игры.
- **Скины.** Ресурспак собирается на лету и применяется только в момент смены скина; первый запуск ждёт прогрузки мира, чтобы перезагрузка ресурсов не наложилась на генерацию спавна.
- **SafeWalk** не включает sneak — движение ограничивается по краю блока, камера и поза остаются обычными.
- **Миксины.** `leto.mixins.json` объявляет 24 клиентских миксина; новые точки вмешательства ставятся с `require = 1`, чтобы несовпадение сигнатуры падало сразу, а не молча.
- **Конфиги.** JSON с автосейвом и записью при выходе; загрузка устойчива к отсутствующим полям и старым конфигам.

---

<div align="center">
  <sub>Сделано для себя. Распространение бинарника — только с разрешения автора.</sub><br><br>
  <a href="https://t.me/horuqe">Telegram</a>
</div>
