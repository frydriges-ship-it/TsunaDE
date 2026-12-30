# TsunaDE

Независимый локальный музыкальный плеер для Android 8+. Перенос версии **1.7.0 (144)** из [Tarja2](https://github.com/frydriges-ship-it/Tarja2/tree/tsuna-de-1.5), исходный коммит [bf60c6d](https://github.com/frydriges-ship-it/Tarja2/commit/bf60c6d14230a0ba602780a8487a7aea4be27dac).

## Сборка APK

Откройте [Actions](https://github.com/frydriges-ship-it/TsunaDE/actions), выберите успешный запуск **Build Android APK** и скачайте артефакт **Tsuna-APK**. Внутри ZIP — `Tsuna-1.7.0.apk`. Сборка выполняется при push в main или вручную, с тестами и проверкой установленного сертификата; затем запускается проверка UI на Android-эмуляторе.

## Подпись и обновления

Application ID: `com.tarjamp.music`. Для установки поверх версий из Tarja2 требуется тот же постоянный ключ подписи. В [Settings → Secrets and variables → Actions](https://github.com/frydriges-ship-it/TsunaDE/settings/secrets/actions) установите прежний секрет `TARJAMP_SIGNING` (JSON с полями `keystore`, `password`, `alias`, где keystore — base64 PKCS12), либо существующий комплект `PLAYER_KEYSTORE_BASE64`, `PLAYER_STORE_PASSWORD`, `PLAYER_KEY_ALIAS`, `PLAYER_KEY_PASSWORD`. Значения нужно брать из собственной защищённой резервной копии. Не публикуйте их и не создавайте новый ключ для обновления. GitHub не возвращает существующие значения секретов. Без исходного ключа workflow не публикует APK.

Ожидаемый SHA-256 сертификата: `5e762b0190ac158f3ff38f511047ad5f23463badda3c90c9688c7864737e7790`.

## Локальная сборка

JDK 17, Android SDK 35, Gradle 8.9. Сценарий Actions подготавливает шрифты OFL и официальный BASS SDK, запускает тесты, выполняет release-сборку и проверяет метаданные APK. Исходники и конфигурация приложения перенесены без изменения версии и applicationId.
