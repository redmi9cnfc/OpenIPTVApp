# OpenIPTV for Samsung TizenOS (v6.4)

Порт **OpenIPTV** для **всех телевизоров Samsung Smart TV на TizenOS** (от **Tizen 2.3 / 2.4** 2015–2016 гг. до **Tizen 9.0+** 2025–2026 гг.).

## Что адаптировано под TizenOS

- **`config.xml`** — манифест Samsung TV с `required_version="2.3"`, `tv-samsung`, поддержкой всех разрешений экрана (`screen.size.all`, `extensive`) и только `public`-привилегиями (`internet`, `tv.inputdevice`, `application.launch`, `network.public`, `productinfo`, `avplay`).
- **`js/tizen-platform.js`** — адаптер TizenOS:
  - Регистрация кнопок пульта Samsung (`ColorF0Red`–`ColorF3Blue`, `ChannelUp`/`ChannelDown`, `MediaPlayPause`, `MediaPlay`, `MediaPause`, `MediaStop`, `MediaRewind`, `MediaFastForward`, `Info`, `Tools`, `Exit`, цифры `0–9`).
  - Корректный выход из приложения через `tizen.application.getCurrentApplication().exit()`.
  - Открытие внешних ссылок в браузере Samsung (`org.tizen.browser`) и запуск приложения YouTube TV (`111299001912`).
  - Получение модели ТВ, прошивки и версии Tizen через `webapis.productinfo` и `tizen.systeminfo`.
  - Обработка `visibilitychange` (многозадачность Samsung TV: пауза/возобновление при сворачивании).
- **`js/player.js`** — двухдвижковый плеер:
  - **Samsung AVPlay** (`<object id="av-player" type="application/avplayer">`) на реальных ТВ Samsung для аппаратного декодирования HLS (`.m3u8`), MPEG-TS (`.ts`), MP4, HEVC, AC3/EAC3.
  - Автоматический fallback на **HTML5 `<video>` + HLS.js** в браузере или при ошибке AVPlay.
- **Совместимость со старыми ТВ**: полифиллы ES5 (`js/polyfills.js`), распаковка `.xml.gz` EPG без `DecompressionStream` (`js/gunzip.js`), CSS-fallback без `var()` для старых WebKit/Chromium (`js/effects.js`).
- **Готовность к Samsung Apps TV Seller Office**: чистый старт без предзагруженных IPTV-плейлистов, только public-привилегии, иконка `512×512`, корректная обработка кнопки `Return (10009)` и `visibilitychange`.

---

## Часть 1. Сборка `.wgt` на EndeavourOS (Arch Linux)

### Шаг 1. Установка системных зависимостей

```bash
sudo pacman -S --needed base-devel curl unzip wget libpng ncurses5-compat-libs \
  webkit2gtk-4.1 java-runtime-openjdk
```

> Если пакета `ncurses5-compat-libs` нет в официальных репозиториях, установите его через AUR (`yay -S ncurses5-compat-libs`) — он может понадобиться старым утилитам Tizen CLI.

### Шаг 2. Установка Tizen Studio CLI и Samsung TV Extension

1. Скачайте официальный **Tizen Studio CLI** (Linux 64-bit) с сайта разработчиков:
   - https://developer.tizen.org/development/tizen-studio/download
   - Выберите `web-cli_Tizen_Studio_*_ubuntu-64.bin` (подходит для EndeavourOS).

2. Сделайте файл исполняемым и установите в `~/tizen-studio`:

```bash
chmod +x ~/Downloads/web-cli_Tizen_Studio_*.bin
~/Downloads/web-cli_Tizen_Studio_*.bin --accept-license ~/tizen-studio
```

3. Добавьте утилиты `tizen` и `sdb` в `PATH`:

```bash
echo 'export PATH="$HOME/tizen-studio/tools:$HOME/tizen-studio/tools/ide/bin:$PATH"' >> ~/.bashrc
source ~/.bashrc
```

4. Установите **Samsung TV Extension** и **Samsung Certificate Extension** через встроенный Package Manager:

```bash
~/tizen-studio/package-manager/package-manager-cli.bin install \
  "TV-SAMSUNG-Extension-Tools" \
  "Certificate-Manager"
```

### Шаг 3. Создание сертификатов Samsung (Author + Distributor)

Для установки на ТВ **и** для публикации в магазине `.wgt` обязан быть подписан.

**Вариант A — через GUI Certificate Manager (самый простой и надёжный):**
```bash
~/tizen-studio/tools/certificate-manager/certificate-manager
```
1. Нажмите **`+`** → выберите **Samsung** → **TV**.
2. Введите имя профиля, например: `OpenIPTVProfile`.
3. Создайте **Author certificate** (войдите в свой Samsung Account, задайте пароль — **сохраните `.p12` файл и пароль!**, он понадобится для всех обновлений в магазине).
4. Создайте **Distributor certificate**:
   - Для теста на своём ТВ: выберите **Public**, введите DUID вашего ТВ (узнаётся командой `sdb capability | grep duid` после подключения к ТВ).
   - Для магазина Samsung Apps: используйте ваш релизный **Author** сертификат (Distributor для публичного магазина переподписывается самой платформой Samsung при прохождении QA).

**Вариант B — быстрый тестовый профиль через CLI (без Samsung Account, для эмулятора/локальной сборки):**
```bash
tizen certificate -a OpenIPTVAuthor -p MyStrongPassword -c RU -st Moscow -ct Moscow -o KraftPlay -n OpenIPTV -f OpenIPTVAuthor
tizen security-profiles add -n OpenIPTVProfile -a ~/tizen-studio-data/keystore/author/OpenIPTVAuthor.p12 -p MyStrongPassword
```

### Шаг 4. Сборка и подпись `.wgt` пакета

```bash
cd /home/kit/AndroidStudioProjects/OpenIPTVApp/OpenIPTVTizenOS

# Очистка старой сборки
rm -rf .buildResult dist
mkdir -p dist

# 1. Сборка веб-проекта
tizen build-web -e "README.md" -e "dist/*" -e ".buildResult/*" -e ".sign/*" -- .

# 2. Упаковка и подпись в .wgt
tizen package -t wgt -s OpenIPTVProfile -o ./dist -- .buildResult
```

Готовый файл появится в `./dist/OpenIPTV.wgt` (или `kpOpenIPTV.OpenIPTV.wgt`).

### Шаг 5. Установка на реальный телевизор Samsung для проверки

1. На ТВ откройте **Apps**, нажмите на пульте **`1 2 3 4 5`**.
2. Включите **Developer Mode** → введите IP-адрес вашего ПК на EndeavourOS → перезагрузите ТВ (зажмите кнопку питания до логотипа Samsung).
3. На компьютере:

```bash
# Подключение к ТВ по Wi-Fi/LAN
sdb connect 192.168.1.XX

# Проверка подключения и получение DUID (если нужно для сертификата)
sdb devices
sdb capability | grep duid

# Установка .wgt на ТВ
tizen install -n ./dist/OpenIPTV.wgt -t <DEVICE_ID_ИЗ_SDB_DEVICES>

# Запуск приложения
tizen run -p kpOpenIPTV.OpenIPTV -t <DEVICE_ID_ИЗ_SDB_DEVICES>
```

### Локальный тест в браузере (без телевизора)

```bash
cd /home/kit/AndroidStudioProjects/OpenIPTVApp/OpenIPTVTizenOS
python3 -m http.server 8080
```
Откройте `http://localhost:8080`. Если браузер блокирует плейлист из-за CORS, укажите прокси в `Настройки → Плейлисты и EPG → CORS-прокси`.

---

## Часть 2. Публикация в магазин приложений Samsung Apps TV

### Шаг 1. Регистрация в Samsung Apps TV Seller Office

1. Перейдите на **https://seller.samsungapps.com/tv** и войдите через **Samsung Account**.
2. Примите соглашения разработчика и заполните профиль **Seller** (имя разработчика / компании, e-mail поддержки, страна).
3. Создайте новое приложение: **Applications → Add New Application**.
4. Выберите платформу **Tizen Web** и загрузите подписанный `.wgt` файл.

### Шаг 2. Обязательные материалы для карточки приложения

Подготовьте заранее:
- **Иконка приложения**: `512 × 512 px`, PNG (уже сгенерирована в `OpenIPTVTizenOS/icon.png`).
- **Большой баннер / логотип** для витрины (по требованиям Seller Office, обычно `1920 × 1080` и `512 × 423` без текста по краям).
- **Скриншоты интерфейса** (4–6 штук, `1920 × 1080`, JPG/PNG): главный экран с категориями, список каналов с EPG, плеер с HUD, настройки.
- **Описание приложения** (EN обязательно, RU дополнительно) и **категория** (Video / Entertainment).
- **Политика конфиденциальности** (публичный URL — например, `PRIVACY.md` на GitHub Pages / репозитории).
- **Тестовый плейлист** в поле **Test Account / QA Note** (поскольку приложение стартует пустым, ревьюерам Samsung нужен тестовый M3U-URL с легальным открытым видеопотоком, чтобы проверить работу плеера!).

### Шаг 3. Pre-Test и QA чеклист Samsung (чтобы не получить отказ)

Перед отправкой проверьте на реальном ТВ Samsung:
1. **Кнопка `Return` (10009)**: на главном экране корректно выходит/предлагает выход, в плеере закрывает HUD/плеер (не ловит «пустой» экран).
2. **Кнопка `Exit` (10182)**: мгновенно закрывает приложение.
3. **Кнопка `Home` / переключение приложений**: видео встаёт на паузу и корректно восстанавливается при возврате (`visibilitychange`).
4. **Отсутствие нелегального контента**: в `.wgt` **нет** предзагруженных пиратских плейлистов. Укажите в заметках для QA, что OpenIPTV — это пустой IPTV-плеер (BYO playlist).
5. **Привилегии в `config.xml`**: используются только `public`-привилегии (нет `partner`-привилегий).
6. **Сеть**: при отсутствии интернета приложение не падает с чёрным экраном, а показывает понятное уведомление.
7. **Удалённое управление**: все интерактивные элементы доступны с D-Pad стрелок пульта без мыши.

### Шаг 4. Отправка на проверку

1. Запустите встроенный **Pre-Test** в Seller Office (автоматическая проверка манифеста, подписи и привилегий).
2. Выберите целевые страны и модельные годы ТВ (благодаря `required_version="2.3"` можно охватить все поддерживаемые годы).
3. Нажмите **Submit** для отправки на модерацию Samsung QA (обычно занимает **3–10 рабочих дней**).
4. После одобрения приложение автоматически появится в **Samsung Apps** на телевизорах.
