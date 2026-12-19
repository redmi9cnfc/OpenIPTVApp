# OpenIPTV for LG webOS (v6.3)

Порт **OpenIPTV** с Android (Kotlin/Compose) на **LG webOS Smart TV**.

## Сборка `.ipk` на EndeavourOS (Arch Linux)

```bash
# 1. Установка Node.js и npm
sudo pacman -S --needed nodejs npm

# 2. Установка официального LG webOS CLI
mkdir -p ~/.npm-global
npm config set prefix '~/.npm-global'
echo 'export PATH="$HOME/.npm-global/bin:$PATH"' >> ~/.bashrc
source ~/.bashrc
npm install -g @webos-tools/cli

# 3. Сборка пакета .ipk
cd /home/kit/AndroidStudioProjects/OpenIPTVApp/OpenIPTVWebOS
ares-package . -o ./dist
```

Готовый файл появится в `./dist/com.kraftplay.openiptv_6.3.0_all.ipk`.

## Установка на телевизор LG

1. Установите **Developer Mode** из LG Content Store на ТВ, войдите и включите **Dev Mode Status** + **Key Server**.
2. На компьютере:
   ```bash
   ares-setup-device -a lgtv -i "host=192.168.1.XX" -i "port=9922" -i "username=prisoner"
   ares-novacom --device lgtv --getkey
   ares-install --device lgtv ./dist/com.kraftplay.openiptv_6.3.0_all.ipk
   ares-launch --device lgtv com.kraftplay.openiptv
   ```

## Локальный тест в браузере (без ТВ)

```bash
cd /home/kit/AndroidStudioProjects/OpenIPTVApp/OpenIPTVWebOS
python3 -m http.server 8080
```
Откройте `http://localhost:8080`. Если браузер блокирует плейлист из-за CORS, укажите прокси в `Настройки -> Плейлисты и EPG -> CORS-прокси`.
