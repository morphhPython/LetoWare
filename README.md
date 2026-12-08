<div align="center">
  <img src="assets/logo.svg" alt="LetoWare" width="132" height="132">

  <h1>LetoWare</h1>

  <p><b>Приватный клиент для Minecraft 1.21.11 на Fabric.</b><br>
  Тёмно-зелёный интерфейс, 111 модулей, один лоадер на C#.</p>

  <p>
    <img src="https://img.shields.io/badge/Minecraft-1.21.11-3C8527?style=for-the-badge&logo=minecraft&logoColor=white" alt="Minecraft 1.21.11">
    <img src="https://img.shields.io/badge/Fabric-0.20.1-DBB69B?style=for-the-badge" alt="Fabric Loader 0.20.1">
    <img src="https://img.shields.io/badge/Java-21-E76F00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21">
    <img src="https://img.shields.io/badge/version-1.0.0-2FD97A?style=for-the-badge" alt="1.0.0">
    <img src="https://img.shields.io/badge/license-All%20Rights%20Reserved-B0413E?style=for-the-badge" alt="All Rights Reserved">
  </p>

  <p>
    <a href="https://t.me/horuqe"><img src="https://img.shields.io/badge/Telegram-@horuqe-26A5E4?style=for-the-badge&logo=telegram&logoColor=white" alt="Telegram"></a>
  </p>

  <p>
    <a href="https://github.com/morphhPython/LetoWare/releases/latest"><img src="https://img.shields.io/badge/Скачать-LetoWareLoader.exe-2FD97A?style=for-the-badge&logo=windows&logoColor=white" alt="Скачать LetoWareLoader.exe"></a>
  </p>
</div>

---

## Скачать

Готовый лоадер — **`LetoWareLoader.exe`** в корне репозитория, он же прикреплён к разделу **Releases**. Jar клиента уже вшит внутрь, рядом ничего не нужно.

1. Скачай `LetoWareLoader.exe`.
2. Запусти, укажи папку `.minecraft`.
3. Нажми **LOAD LETOWARE**.

## Что это

LetoWare — клиент под **Minecraft 1.21.11** и **Fabric Loader 0.20.1**. Один jar, без лишних зависимостей кроме Fabric API: настройки, темы, HUD и конфиги лежат рядом с игрой и переживают перезапуск.

- **111 модулей** в девяти категориях: Combat, Movement, Render, Skins, Player, World, Misc, Exploit и HUD.
- **ClickGUI** на `Right Shift` — тёмно-зелёная палитра, поиск, избранное, привязки из чата.
- **HUD-редактор** — 13 виджетов, перетаскивание мышью, сохранение раскладки.
- **10 тем** с собственным акцентом.
- **Один лоадер** — `LetoWareLoader.exe`: выбираешь папку `.minecraft`, одна кнопка, jar вшит внутрь и всегда перезаписывается свежим.

## В цифрах

| Модули | HUD-виджеты | Темы | Миксины |
|:------:|:-----------:|:----:|:-------:|
| **111** | **13** | **10** | **24** |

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

## Установка

### Лоадер

1. Запусти `LetoWareLoader.exe`.
2. Укажи папку `.minecraft` — ту, где лежат `mods`, `saves`, `versions`.
3. Нажми **LOAD LETOWARE**.

Лоадер разложит клиент в `<.minecraft>\LetoWare\`, проверит Fabric Loader и Fabric API, положит jar в `mods` и запустит игру.

### Вручную

1. Установи **Fabric Loader 0.20.1+** для Minecraft **1.21.11**.
2. Положи **Fabric API 0.141.6+1.21.11** и `letoware-1.0.0.jar` в `.minecraft/mods`.
3. Запусти профиль Fabric.

## Сборка

Нужен **JDK 21** и **.NET Framework 4.x** (его `csc.exe` уже есть в Windows). Gradle идёт через wrapper.

```powershell
# только мод
.\gradlew.bat build
# jar: build\libs\letoware-1.0.0.jar
```

Полная сборка — мод, лоадер и свежий exe:

```powershell
.\build-deploy.ps1
```

Скрипт собирает jar, вшивает его в `LetoWareLoader.exe` и кладёт exe в корень. С `-Deploy` дополнительно раскидывает jar по найденным установкам Minecraft:

```powershell
.\build-deploy.ps1 -Deploy
```

`build.ps1` — короткая сборка мода: ищет `JAVA_HOME` или локальный `jdk\`, гоняет `gradle build` и обновляет payload лоадера.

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
| `.toggle <module>` | включить/выключить модуль |
| `.bind <module> <key>` | привязать модуль к клавише |
| `.config <name\|list\|save\|load>` | конфиги |
| `.theme <name\|list\|next>` | темы |
| `.hud` | редактор HUD |
| `.friend <add\|remove> <name>` | друзья |
| `.panic` | выключить всё |
| `.vclip <blocks>` | вертикальный телепорт |
| `.reload` | перечитать конфиг |

## Скины

Отдельная вкладка **Skins** в ClickGUI — три модуля, каждый со своим выбором.

| Модуль | Что меняет | Пресеты |
|--------|------------|---------|
| `SwordSkin` | текстуру любого меча | Karambit, M9, Butterfly, Talon, Flip, Bowie, Custom |
| `BowSkin` | лук и все три кадра натяжения | AWP, Scout, Custom |
| `TotemSkin` | тотем | Gold, Custom |

Своя картинка: положи PNG в папку `skins/` рядом с конфигами (`.minecraft/LetoWare/skins/` через лоадер, `config/letoware/skins/` при ручной установке) и выбери **Custom**.

```
skins/sword.png    все мечи
skins/bow.png      лук
skins/totem.png    тотем
```

Прозрачный фон работает, неквадратные картинки обрезаются по центру. Клиент сам собирает из них ресурспак `resourcepacks/LetoWareSkins`, ставит его первым в списке и перезагружает ресурсы при смене скина. Геометрия предметов остаётся ванильной — меняется только текстура, поэтому сервер ничего не замечает.

## Файлы

```
.minecraft/
├── mods/
│   └── letoware-1.0.0.jar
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
│   ├── modules/                combat, movement, render, player, world, misc, exploit
│   ├── hud/                    13 виджетов + HudManager
│   ├── gui/                    ClickGUI, HudEditor
│   ├── render/                 Render2D, Render3D, Projection
│   ├── config/                 JSON-конфиги, автосейв
│   ├── theme/                  10 палитр
│   ├── util/                   Rotations, Packets, Blocks, SmoothAim, Timer
│   └── mixin/                  24 миксина
├── src/main/resources/         fabric.mod.json, leto.mixins.json
└── Loader/                     WinForms-лоадер: LoaderForm.cs, Launcher.cs
```

## Технические детали

- **Проекция.** ESP и Nametags берут реальную FOV кадра из `GameRenderer`, а не считают её на глаз — рамки не расходятся с моделью при смене FOV и зума. `AspectRatio` масштабирует клип-пространство по X и ту же поправку отдаёт в `Projection`.
- **DiscordRPC.** Пайп Discord пишет ровно один поток и только пишет. `RandomAccessFile` держит один указатель и синхронизирует чтение/запись на объекте: блокирующий `readFully` в прошлой версии держал монитор и вешал и обновление карточки, и выход из игры.
- **SafeWalk** не включает sneak — движение ограничивается по краю блока, камера и поза остаются обычными.
- **Миксины.** `leto.mixins.json` объявляет 24 клиентских миксина; новые точки вмешательства ставятся с `require = 1`, чтобы несовпадение сигнатуры падало сразу, а не молча.
- **Конфиги.** JSON с автосейвом и записью при выходе; загрузка устойчива к отсутствующим полям и старым конфигам.

---

<div align="center">
  <sub>Сделано для себя. Распространение бинарника — только с разрешения автора.</sub><br><br>
  <a href="https://t.me/horuqe">Telegram</a>
</div>
