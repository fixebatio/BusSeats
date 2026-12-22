# BusSeats

Офлайн-справочник схем мест в автобусах для iPhone (iOS 17+). SwiftUI, без сети и сторонних библиотек.

> **Нужна версия для Android?** Она лежит в папке [`BusSeatsAndroid/`](BusSeatsAndroid/README.md): Kotlin + Jetpack Compose, Material 3, тот же справочник `buses.json` и дизайн, поддержка Android 8.0+ (включая Android 17 на Xiaomi 14 и Samsung Galaxy S26). Готовый APK собирается через GitHub Actions (`Build Android APK`) и публикуется в релизе `android-latest`.

> **Новичок и нужна инструкция «буквально по кнопкам»?** Откройте [ПОШАГОВАЯ_ИНСТРУКЦИЯ.md](ПОШАГОВАЯ_ИНСТРУКЦИЯ.md): там разобраны подготовка Xcode, запуск на iPhone, сборка `.ipa`, GitHub Actions без Mac, AltStore и SideStore, режим разработчика и частые ошибки.

## Возможности

- Поиск по госномеру или марке: регистронезависимо, через `.uppercased()` для запроса и данных.
- Сегментированный переключатель «По номеру» / «По марке» в стиле Material 3.
- Один результат — сразу переход к схеме; несколько — список карточек; ничего — состояние «Автобус не найден».
- Схема мест: ряды по 44×44 pt, пустышки `" "` — прозрачные разделители, нажатие на место даёт только лёгкую вибрацию.
- Пустая схема (`seats: []`) — состояние «Схема мест пока не заполнена».
- Светлая и тёмная тема, палитра и типографика Material 3.
- Данные читаются из `buses.json` в бандле приложения.
- **Настройки** (иконка шестерёнки в правом верхнем углу экрана поиска):
  - выбор темы: «Системная», «Светлая», «Тёмная» и **AMOLED** (фон `#000000`) — выбор сохраняется на телефоне;
  - **«Добавить автобус»**: ввод марки и/или номера; если такой автобус уже есть в справочнике — открывается редактор его схемы мест, если нет — создаётся новый автобус; если подходят несколько — выбор из списка;
  - **редактор схемы мест**: сетка 4×4 с кнопками «+ ряд» / «− ряд» и «+ место» / «− место» (до 20×10), тап по клетке открывает ввод номера/подписи места вручную (например, `50` или `M1`; пустым клеткам предлагается число на 1 больше уже введённого), «Убрать место» делает клетку проходом, «Сохранить» записывает схему на телефон;
  - **«Мои автобусы»**: список созданных вами автобусов с изменением и удалением;
  - **«О приложении»**: версия, краткое описание и ссылка на Telegram автора — [@fixebatuo](https://t.me/fixebatuo).

## Структура проекта

```text
BusSeats/
├── BusSeats.xcodeproj/                  # готовый проект Xcode (можно открыть сразу)
│   ├── project.pbxproj
│   ├── project.xcworkspace/contents.xcworkspacedata
│   └── xcshareddata/xcschemes/BusSeats.xcscheme
├── BusSeats/
│   ├── BusSeatsApp.swift                # точка входа, @StateObject BusStore и AppPreferences, палитра по теме
│   ├── DesignSystem.swift               # Color(hex:), AppColors (включая AMOLED), типографика, метрики, стили кнопок
│   ├── Models/
│   │   ├── Bus.swift                    # Codable, Identifiable, Hashable; title и seatCount
│   │   └── AppTheme.swift               # темы «Системная»/«Светлая»/«Тёмная»/«AMOLED» и AppPreferences (UserDefaults)
│   ├── Stores/
│   │   └── BusStore.swift               # встроенные + пользовательские автобусы, изменения схем, поиск и сохранение
│   ├── Views/
│   │   ├── SearchView.swift             # экран поиска, шестерёнка настроек, карточка результата
│   │   ├── SeatMapView.swift            # экран схемы мест
│   │   ├── SettingsView.swift           # настройки: темы, «Добавить автобус», «Мои автобусы», «О приложении»
│   │   ├── AddBusView.swift             # форма «Добавить автобус» и выбор из нескольких совпадений
│   │   └── SeatEditorView.swift         # редактор схемы мест (сетка, +/− ряд и место, сохранить)
│   └── Resources/
│       └── buses.json                   # локальный справочник (11 автобусов)
├── .github/workflows/build-ipa.yml      # сборка unsigned .ipa в GitHub Actions
├── .gitignore
└── README.md
```

## Дизайн-система

| Токен | Светлая | Тёмная |
|---|---|---|
| Фон | `#F8F9FA` | `#121212` |
| Поверхность карточек | `#FFFFFF` | `#1E1E1E` |
| Поверхность-контейнер (поля, чипы, места) | `#EEF0F3` | `#2A2A2A` |
| Акцент (`primary`) | `#1A73E8` | `#8AB4F8` |
| Текст на акценте (`onPrimary`) | `#FFFFFF` | `#0B2B57` |
| Основной текст | `#1F1F1F` | `#E8EAED` |
| Вторичный текст | `#5F6368` | `#9AA0A6` |
| Успех | `#1E8E3E` | `#81C995` |
| Ошибка | `#D93025` | `#F28B82` |

В тёмной теме текст на голубой кнопке сделан тёмным (`#0B2B57`) ради контраста WCAG; в светлой — белый, как в ТЗ.

Типографика: Display Small 36 Regular, Headline Medium 28 Regular, Title Large 22 Medium, Title Medium 16 Medium, Body Large 16 Regular, Body Medium 14 Regular, Label Large 14 Medium (SF Pro, `.system`).

Формы: карточки 28 pt, поля и кнопки 16 pt, места 12 pt. Отступы: 16 pt по краям, 12 pt между элементами, 24 pt между секциями. Тень только у карточек: чёрный, opacity 0.08, radius 8, y 2.

Палитра реализована без UIKit: `Color(hex:)` и `Color(light:dark:scheme:)`, а `AppColors` выбирает пару по `@Environment(\.colorScheme)` и раздаётся через `EnvironmentValues.appColors`. Поэтому соблюдено требование «только SwiftUI и Foundation».

## Модель данных

```json
{
  "id": "1",
  "marka": "YUTONG",
  "number": "А123ВС",
  "seats": [
    ["41", "42", "43", "44", "45"],
    ["M1", "M2", " ", "M3", "M4"]
  ]
}
```

- `seats` — внешний массив = ряды, внутренний = места.
- `" "` (или пустая строка) — прозрачная пустышка-разделитель, например проход.
- `seats: []` — схема не заполнена.
- В `Resources/buses.json` 11 автобусов: YUTONG, HYNDAI, KIA, NEFAZ, LIAZ, PAZ, VOLGABUS. Марка `HYNDAI` сохранена как в ТЗ; если нужна правильная `HYUNDAI`, замените все вхождения в JSON (поиск идёт по точному вхождению подстроки).

### Где хранятся настройки и свои автобусы

- **Тема** — в `UserDefaults` (ключ `busseats.theme`: `system`, `light`, `dark`, `amoled`).
- **Пользовательские автобусы и изменённые схемы встроенных** — в файле `Application Support/BusSeats/user_buses.json` внутри песочницы приложения (`{"custom": [...], "overrides": {"id автобуса": [[места]]}}`). Встроенные автобусы остаются в бандле нетронутыми: для них хранится только изменённая схема мест поверх исходной. Свои автобусы получают id вида `custom-<UUID>`.
- Всё работает офлайн; при переустановке приложения пользовательские данные удаляются вместе с ним.

Поиск использует `contains` после `trimmingCharacters` и `.uppercased()`: запрос `yutong` найдёт `YUTONG`, `а123` — `А123ВС`. Для поиска по марке `YUTONG` вернёт два автобуса (карточки), `А123ВС` — один (сразу схема).

## Быстрый старт с готовым проектом

1. Установите Xcode 15 или новее (лучше Xcode 16+), iOS 17+ SDK.
2. Откройте `BusSeats.xcodeproj`.
3. Выберите target **BusSeats** → вкладка **Signing & Capabilities**:
   - включите **Automatically manage signing**;
   - выберите свою **Team** (Apple ID достаточно: Xcode → Settings → Accounts → «+» → Apple ID);
   - замените **Bundle Identifier** `com.example.BusSeats` на уникальный, например `com.вашеимя.BusSeats`.
4. Выберите симулятор iPhone (например, iPhone 15/16, iOS 17+) и нажмите **Run (⌘R)**.
5. Для проверки тёмной темы: в симуляторе **Features → Toggle Appearance** (⌘⇧A) или в реальном iPhone «Настройки → Экран и яркость».

Проверьте `buses.json`: он уже включён в Build Phase «Copy Bundle Resources» в `project.pbxproj`.

## Вариант без готового .xcodeproj: создание проекта вручную

1. **Xcode → File → New → Project… → iOS → App.**
   - Product Name: `BusSeats`;
   - Interface: **SwiftUI**;
   - Language: **Swift**;
   - Testing System: **None**;
   - Storage: **None**;
   - Minimum Deployment: **iOS 17.0**.
2. Сохраните проект. Удалите созданные шаблоном `ContentView.swift` и `BusSeatsApp.swift` (Move to Trash), чтобы не было дублей `@main` и лишних файлов.
3. Создайте группы (правый клик в навигаторе → New Group): `Models`, `Stores`, `Views`, `Resources`. В корень target добавьте `BusSeatsApp.swift` и `DesignSystem.swift`, в группы — файлы из одноимённых папок этого репозитория.
   - Удобнее: перетащить внутреннюю папку `BusSeats` (ту, где лежат `BusSeatsApp.swift`, `Models`, `Stores`, `Views`, `Resources`; не `.xcodeproj`) в навигатор Xcode, выбрать **Create groups** (не folder references), отметить Target Membership → **BusSeats** для всех `.swift` и `buses.json`.
4. **buses.json в бандл.** Выберите `buses.json` → File Inspector (⌥⌘1) → Target Membership → галочка **BusSeats**. Затем target → **Build Phases → Copy Bundle Resources** → убедитесь, что `buses.json` есть в списке. Если файла нет — перетащите его туда.
5. Вручную создавать `Info.plist` не нужно: в готовом проекте используется `GENERATE_INFOPLIST_FILE = YES`, а для ручного проекта Xcode 15+ генерирует его сам.

## Сборка .ipa

### Вариант A. Archive → Export в Xcode

1. В **Signing & Capabilities** выберите Team и уникальный Bundle Identifier.
2. Подключите iPhone (для бесплатного Apple ID — обязательно, чтобы устройство попало в профиль) или выберите **Any iOS Device (arm64)** в списке устройств.
3. **Product → Archive** (нужна конфигурация Release; Xcode использует её для архива).
4. В Organizer откройте архив → **Distribute App**:
   - для бесплатного Apple ID / установки вручную: **Debugging** (в старых версиях Xcode — **Development**) → Export; подпись Automatic, выберите Team;
   - для платного сертификата и установки на зарегистрированные устройства: **Release Testing → Ad Hoc** (в старых Xcode — **Ad Hoc**), нужен UDID устройства;
   - для TestFlight / App Store: **App Store Connect** (нужен платный аккаунт и иконка приложения).
5. Укажите папку экспорта — внутри появится `BusSeats.ipa`.

### Вариант B. Из терминала на Mac

```bash
cd BusSeats

# Архив (подставьте свою команду и Bundle ID при необходимости)
xcodebuild -project BusSeats.xcodeproj \
  -scheme BusSeats \
  -configuration Release \
  -destination 'generic/platform=iOS' \
  -archivePath build/BusSeats.xcarchive \
  -allowProvisioningUpdates \
  archive
```

Создайте `ExportOptions.plist` (пример для development-экспорта):

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
    <key>method</key>
    <string>development</string>
    <key>signingStyle</key>
    <string>automatic</string>
    <key>teamID</key>
    <string>ВАШ_TEAM_ID</string>
    <key>destination</key>
    <string>export</string>
</dict>
</plist>
```

```bash
xcodebuild -exportArchive \
  -archivePath build/BusSeats.xcarchive \
  -exportOptionsPlist ExportOptions.plist \
  -exportPath build/ipa \
  -allowProvisioningUpdates
```

Team ID можно посмотреть на developer.apple.com в разделе Membership (для бесплатного Apple ID он тоже есть) или в выводе `security find-identity -v -p codesigning`.

### Вариант C. Неподписанный .ipa (удобно для SideStore/AltStore)

Если не хотите возиться с сертификатами на Mac, соберите неподписанный IPA — его подпишет SideStore/AltStore вашим Apple ID:

```bash
xcodebuild -project BusSeats.xcodeproj \
  -scheme BusSeats \
  -configuration Release \
  -sdk iphoneos \
  -derivedDataPath build \
  CODE_SIGNING_ALLOWED=NO CODE_SIGNING_REQUIRED=NO CODE_SIGN_IDENTITY="" \
  build

rm -rf build/ipa && mkdir -p build/ipa/Payload
cp -R build/Build/Products/Release-iphoneos/BusSeats.app build/ipa/Payload/
(cd build/ipa && zip -qry ../BusSeats-unsigned.ipa Payload)
```

Готовый `build/BusSeats-unsigned.ipa` можно сразу передавать в SideStore/AltStore.

## Установка на iPhone

### Бесплатный Apple ID: SideStore или AltStore

Бесплатный аккаунт даёт профиль разработчика на **7 дней**, затем приложение перестаёт запускаться, пока подпись не обновят. Ограничения Apple: одновременно не более 3 приложений от одного бесплатного Apple ID и лимит регистраций App ID (10 за 7 дней), поэтому каждой пересборке с новым Bundle ID лучше не плодить новые идентификаторы.

**SideStore (удобнее для автообновления):**
1. Установите SideStore на iPhone по официальной инструкции (нужен компьютер с AltServer/SideStore-installer или JitterBug; один раз создаётся pairing-файл и локальный VPN-профиль).
2. На iPhone: **Настройки → Основные → VPN и управление устройством** → доверяйте профилю разработчика.
3. Скачайте `BusSeats.ipa` на iPhone (AirDrop, iCloud Drive, файлы).
4. Откройте SideStore → **My Apps** → **«+»** → выберите IPA → войдите Apple ID (можно создать отдельный бесплатный Apple ID) → подождите установку.
5. Доверяйте профилю: **Настройки → Основные → VPN и управление устройством → Разработчик приложения → Доверять**.
6. Для фонового обновления подписи оставьте включённым локальный VPN SideStore и разрешите фоновое обновление. Если автообновление не сработало — откройте SideStore и нажмите **Refresh All** до истечения 7 дней.

**AltStore:**
1. Установите AltServer на Windows или macOS (с официального сайта altstore.io), подключите iPhone кабелем или по одной Wi‑Fi-сети.
2. AltServer → **Install AltStore** → выберите iPhone → введите Apple ID.
3. Доверяйте профилю AltStore в настройках iPhone.
4. Откройте AltStore → **My Apps** → **«+»** → выберите `BusSeats.ipa`.
5. Раз в 7 дней подключайтесь к AltServer (тот же компьютер/сеть) и нажимайте **Refresh All** в AltStore либо включите фоновое обновление через AltServer.

### Платный сертификат Apple Developer Program

- **Ad Hoc:** зарегистрируйте UDID iPhone в Apple Developer → Devices, соберите архив и экспортируйте через **Release Testing / Ad Hoc**. Профиль действует 1 год, приложение ставится на зарегистрированные устройства (до 100 устройств в год) через Apple Configurator, Xcode → Devices and Simulators, либо через AltStore/SideStore.
- **TestFlight:** загрузите сборку в App Store Connect → TestFlight. Внутренние тестеры (до 100) получают сборку сразу, внешние (до 10 000) — после краткого бета-ревью; сборка живёт 90 дней.
- **App Store:** публикация навсегда, но нужны иконка приложения (1024×1024), скриншоты, описание и ревью Apple. Сейчас в проекте нет `Assets.xcassets` с иконкой — добавьте `AppIcon` перед публикацией.

## Если Mac нет

### GitHub Actions (macOS-раннер) — бесплатно для публичных репозиториев

В проекте уже есть workflow `.github/workflows/build-ipa.yml`: он собирает неподписанный `BusSeats-unsigned.ipa` и прикрепляет его артефактом к запуску.

1. Загрузите папку `BusSeats` в GitHub-репозиторий (можно публичный).
2. Вкладка **Actions** → **Build unsigned IPA** → **Run workflow** (или сделайте push).
3. После завершения скачайте артефакт `BusSeats-unsigned-ipa`, распакуйте и установите `.ipa` через SideStore/AltStore.
4. Для подписанного IPA добавьте секреты: `.p12`-сертификат (base64), пароль, provisioning profile (base64), Team ID; в workflow импортируйте сертификат в keychain и передайте `CODE_SIGN_STYLE=Manual`, `CODE_SIGN_IDENTITY`, `PROVISIONING_PROFILE_SPECIFIER`. Для бесплатного Apple ID проще остаться на неподписанном IPA + SideStore.

Примечание: «ios-builder» — это сторонние маркетплейс-actions; надёжнее использовать штатный `xcodebuild` на `macos-15` (как в приложенном workflow), без зависимости от сторонних экшенов.

### Облачный Mac

- **MacinCloud**, **AWS EC2 Mac**, **Scaleway Mac mini**, **Hetzner Mac** и аналоги: арендуйте Mac с установленным Xcode 15+.
- Загрузите проект (Git или архив), откройте `.xcodeproj`, в **Xcode → Settings → Accounts** войдите своим Apple ID.
- Соберите `.ipa` по инструкции выше. Если iPhone физически не подключён к облачному Mac, используйте вариант C (unsigned IPA) + SideStore/AltStore либо платный сертификат и Ad Hoc/TestFlight.
- **GitHub Codespaces не подходит:** это Linux-контейнеры; macOS доступен только в GitHub Actions на macOS-раннерах (или в платных macOS-облаках).

## Что проверить после установки

| Сценарий | Запрос | Ожидание |
|---|---|---|
| По номеру, один результат | `А123ВС` или `а123вс` | Сразу открывается схема «YUTONG, А123ВС», 9 мест |
| По номеру, несколько | `А` (кириллица) | Список из 3 карточек: А123ВС, Р864ХА, У975АК |
| По марке, несколько | `YUTONG` или `yutong` | 2 карточки: А123ВС и Е789КХ |
| Марка, минивэн | `KIA` | 2 карточки: К321МН и М654ОР |
| Пустая схема | `В456ЕК` | «HYNDAI, В456ЕК» и «Схема мест пока не заполнена» |
| Не найдено | `Х000ХХ` | Иконка и текст «Автобус не найден» |
| Пустой запрос | нажать «Найти» с пустым полем | Красная рамка и подсказка «Введите номер автобуса» / «Введите марку автобуса» |
| Нажатие на место | тап по любому месту | Ничего не меняется, только лёгкая вибрация (на устройстве) |
| Разделитель `" "` | схема Е789КХ | Между парами мест пустое пространство |
| Тёмная тема | Features → Toggle Appearance (при теме «Системная») | Фон `#121212`, карточки `#1E1E1E`, места `#2A2A2A`, акцент `#8AB4F8` |
| AMOLED | Настройки → «AMOLED» | Фон `#000000`, карточки `#0E0E10`, контейнеры `#1C1C1F`, акцент `#8AB4F8` |
| Своя тема | Настройки → «Светлая» / «Тёмная» | Тема не зависит от системной и сохраняется после перезапуска |
| Добавить существующий | Настройки → «Добавить автобус» → марка `YUTONG`, номер `а123вс` → «Продолжить» | Открывается редактор схемы автобуса «YUTONG, А123ВС» |
| Добавить новый | Настройки → «Добавить автобус» → марка `MAN`, номер `Е001ЕЕ` → «Продолжить» → отметить места → «Сохранить» | Новый автобус появляется в «Мои автобусы» и находится поиском |
| Несколько совпадений | Настройки → «Добавить автобус» → марка `KIA` → «Продолжить» | Заголовок «Выберите автобус» и две карточки: К321МН и М654ОР |
| Удалить свой автобус | Настройки → «Мои автобусы» → корзина → «Удалить» | Автобус исчезает из справочника; встроенные удалить нельзя |
| О приложении | Настройки → «О приложении» → Telegram `@fixebatuo` | Открывается чат `https://t.me/fixebatuo` |

## Частые проблемы

- **«Файл buses.json не найден…»** — файл не попал в Copy Bundle Resources. Проверьте Target Membership и Build Phases → Copy Bundle Resources; затем Clean Build Folder (⇧⌘K) и пересоберите.
- **«Не удалось прочитать справочник…»** — ошибка в JSON: проверьте запятые, кавычки и массив `seats`. Валидировать можно командой `python -m json.tool BusSeats/Resources/buses.json`.
- **Xcode ругается на подпись** — выберите Team в Signing & Capabilities и смените Bundle Identifier на уникальный; для бесплатного Apple ID подключите iPhone кабелем и доверяйте сертификату разработчика.
- **Приложение перестало открываться через 7 дней** — истёк бесплатный профиль. Обновите подпись в SideStore/AltStore.
- **На iPhone не находится по «HYUNDAI»** — в данных марка записана как `HYNDAI` (как в ТЗ). Замените в `buses.json` на `HYUNDAI` и пересоберите, либо ищите `HYNDAI`.
- **Нужна другая схема мест** — проще всего через приложение: шестерёнка → «Добавить автобус» → введите марку/номер существующего автобуса или создайте новый и отметьте места в редакторе (изменения сохранятся на телефоне). Для изменения базового справочника для всех можно отредактировать `buses.json`: ряды и места — строки; `" "` — пустышка; `[]` — пустая схема, затем пересобрать/переустановить сборку.

## Примечание о проверке

В среде подготовки проекта была Windows без Xcode: Swift-файлы проверены синтаксическим парсером, `buses.json` — валидатором JSON, проектные файлы — проверкой ссылок и XML. Финальную компиляцию и установку нужно выполнить в Xcode 15+ или на macOS-раннере по шагам выше. Целевая версия — iOS 17.0, поэтому используются API iOS 17: `.sensoryFeedback`, `.onChange(of:) { _, _ in }`, `NavigationStack`.
