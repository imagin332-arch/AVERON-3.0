# AVERON (Fabric, Minecraft 26.1.2)

Модульный клиент: ClickGUI + HUD + модули. **Right Shift** открывает меню.

## Получить jar (самый простой способ)
1. Создай репозиторий на GitHub, залей туда содержимое этой папки (включая `.github`).
2. Открой вкладку **Actions** -> **Build AVERON** -> дождись зелёной галочки.
3. Скачай артефакт **AVERON-jar**, положи jar из него в `.minecraft/mods` вместе с Fabric API.

## Локальная сборка
JDK 25 + Gradle 9.5.0: `gradle build` -> `build/libs/averon-0.3.0.jar`.
Версии проверь на https://fabricmc.net/develop (gradle.properties).

## Конфиг
`.minecraft/config/averon.json`

## HUD
Открой чат (T) — элементы HUD можно перетаскивать мышью, ПКМ сбрасывает элемент. Позиции сохраняются в конфиге; есть 3 раскладки. Каждый элемент HUD — вкладка **HUD** в меню (Right Shift) со своими настройками.
