<div align="center">

<img src="play_assets/play_icon_512_transparent.png" alt="ToBeVPN TV" width="160" height="160" />

# ToBeVPN TV

**VPN-клиент для Android TV и LG webOS с подпиской, выбором серверов и встроенными обновлениями — управление пультом.**

[![Latest Release](https://img.shields.io/github/v/release/Shoolife/ToBeVPN-TV?display_name=tag&sort=date&color=4CAF50&label=release)](https://github.com/Shoolife/ToBeVPN-TV/releases/latest)
[![Android TV](https://img.shields.io/badge/Android%20TV-9%2B-3A8DFF?logo=androidtv&logoColor=white)](#)
[![LG webOS](https://img.shields.io/badge/LG%20webOS-3.x%2B-A50034)](webos-port/)

</div>

---

## Что это

ToBeVPN TV — нативный клиент к VPN-сети для телевизоров и приставок на Android TV. Защищённое подключение, управление подпиской, привязка устройства через QR, сетка серверов с пингом и автоматическим выбором лучшего, встроенный обновлятор — всё это в интерфейсе под телевизор, полностью управляемом с пульта (D-pad).

Для телевизоров LG на webOS с root-доступом (Homebrew Channel) есть отдельная версия в [`webos-port/`](webos-port/). Обе выходят под одним тегом `v*-tv`: в релизе лежат APK и AAB для Android TV и `ToBeVPN-TV-<версия>-webos.ipk` для LG.

## Главное

| | |
|--|--|
| 🛡️ **Защищённое подключение** | VLESS + REALITY (XHTTP) и Hysteria2 на ядре Xray, системный VPN через TUN |
| 📺 **Интерфейс под ТВ** | Полная навигация пультом (D-pad), тёмная и светлая темы |
| 🔐 **Привязка по QR** | Вход без логина/пароля — сканирование QR камерой телефона |
| 💳 **Подписка** | Текущий тариф, лимиты, продление и покупка через Telegram (QR) |
| 🌍 **Выбор сервера** | Сетка серверов с пингом и флагами, автовыбор самого быстрого, недоступные уходят вниз |
| 🎯 **Приложения VPN** | Все приложения, только выбранные или все, кроме выбранных |
| 🖥️ **Управление устройствами** | Просмотр и отвязка привязанных устройств |
| 🚦 **Speed test** | Замер скорости, в том числе через активный туннель |
| 📈 **Статистика** | Локальные сессии, трафик и длительность подключения |
| 🔄 **Обновления** | Google Play обновляет магазинную сборку; APK с GitHub сохраняет встроенное обновление |
| 🎁 **Рефералы и промокоды** | Приглашения, бонусы и скидки прямо с телевизора |
| 🛟 **Поддержка и диагностика** | Частые вопросы, связь с поддержкой, сбор логов |
| 🎄 **Новогоднее оформление** | Снег, иней на карточках и праздничная заставка с 1 декабря по 14 января (отключается в настройках) |
| 🌐 **RU / EN** | Переключение языка интерфейса |
| 🔒 **Шифрование данных** | Локальная БД зашифрована, ключ в Android Keystore |
| 🛟 **Fallback proxy** | При недоступности основного бэкенда — автоматический повтор через резервный маршрут |

## Скриншоты

<div align="center">
  <table>
    <tr>
      <td align="center"><b>Главный экран</b></td>
      <td align="center"><b>Серверы</b></td>
    </tr>
    <tr>
      <td><img src="docs/screenshots/tv-2026-12/home.png" alt="Главный экран ToBeVPN Android TV" width="420" /></td>
      <td><img src="docs/screenshots/tv-2026-12/servers.png" alt="Выбор сервера ToBeVPN Android TV" width="420" /></td>
    </tr>
    <tr>
      <td align="center"><b>Подписка</b></td>
      <td align="center"><b>Тест скорости</b></td>
    </tr>
    <tr>
      <td><img src="docs/screenshots/tv-2026-12/subscription.png" alt="Подписка ToBeVPN Android TV" width="420" /></td>
      <td><img src="docs/screenshots/tv-2026-12/speed-test.png" alt="Тест скорости ToBeVPN Android TV" width="420" /></td>
    </tr>
    <tr>
      <td align="center"><b>Устройства</b></td>
      <td align="center"><b>Настройки</b></td>
    </tr>
    <tr>
      <td><img src="docs/screenshots/tv-2026-12/devices.png" alt="Управление устройствами ToBeVPN Android TV" width="420" /></td>
      <td><img src="docs/screenshots/tv-2026-12/settings.png" alt="Настройки ToBeVPN Android TV" width="420" /></td>
    </tr>
  </table>
</div>

## Безопасность

- Локальная БД зашифрована, ключ хранится в аппаратном Android Keystore.
- Чувствительные данные (токены, ключ подписки) исключены из резервного копирования.
- Backend-хосты не хранятся в исходниках — подставляются при сборке.
- Авторизация без долгоживущих токенов на устройстве.

## Связанные репозитории

- **Android-клиент:** [ToBeVPN-Android](https://github.com/Shoolife/ToBeVPN-Android) — нативный клиент для телефонов
- **Desktop-клиент:** [ToBeVPN-Desktop](https://github.com/Shoolife/ToBeVPN-Desktop) — Windows / Linux / macOS

## Roadmap

- [x] Поддержка протокола Hysteria2
- [x] Автовыбор сервера по задержке
- [x] Версия для LG webOS
- [ ] Виджет быстрого подключения на главном экране Android TV
- [ ] Поддержка пульта с голосовым вводом для поиска сервера

## Contributing

Issue welcome. PR — лучше предварительно обсудить через issue. Коммиты — present tense, conventional commits не обязательны но приветствуются.

## Лицензия

Проприетарное приложение. Исходный код предоставляется для прозрачности и self-host'инга — коммерческое использование/перепродажа запрещены.

---

<div align="center">
  <sub>Сделано с ❤️ командой <b>ToBeVPN × Meow VPN</b></sub>
</div>
