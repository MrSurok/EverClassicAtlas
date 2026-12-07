# EverClassic Atlas

EverClassic Atlas — открытый, свободно распространяемый, некоммерческий фанатский проект, посвящённый EverQuest II. Карты, точки интереса, Инфоцентр, транспортные маршруты, поиск, избранное и инструменты планирования.

EverClassic Atlas is an open-source, freely distributed, non-commercial fan project dedicated to EverQuest II.

Автор и инициатор / Creator: Surok.

## Каталог и поиск / Catalog and search

Каталог локаций содержит разделы «Зоны», «Инстансы» и «Иное». Карты открываются по идентификаторам активной базы данных; недоступные карты не открываются. Поиск поддерживает русские и английские названия, псевдонимы и MapStyle. Инфоцентр сохраняет иерархию разделов и доступные варианты исходных текстов.

The location catalog follows the zone, instance and miscellaneous hierarchy. Map availability is resolved against the active database. Search supports Russian and English names, aliases and MapStyle identifiers. The InfoCenter preserves its section hierarchy and available source text variants.

## Обязательные требования к данным / Data requirements

[Мультиязычность и сохранение утверждённых калибровок](docs/requirements/multilingual-data-and-calibration-preservation.md) — обязательное дополнение к ТЗ от 03.12.2026. Исходные английские и русские варианты сохраняются; утверждённая геометрия не пересчитывается повторно.

## Текущая очередь и порядок продолжения / Current work

Обязательный [реестр выполненных работ и их применимости](docs/work-applicability-register.md). Перед новой задачей сверить HEAD и этот реестр. Исторические планы не являются действующей очередью. Шесть HD-карт технически интегрированы; практическая приёмка отдельно. Не повторять выполненные исследования без конкретного основания.

## Сборка / Build

Бета-кандидат: 0.9.3 Beta 1, versionCode 22. Android 6.0 и новее.

Для установки скачайте подписанный APK из раздела Releases. Поверх предыдущей подписанной беты установите APK обычным обновлением Android.

Beta candidate: 0.9.3 Beta 1, versionCode 22. Download the signed APK from Releases. Android 6.0 or later is required.

Android SDK 35, JDK 17, Gradle 8.9, Android Gradle Plugin 8.7.3. Android API 23+.

Откройте проект в Android Studio или выполните `gradle :app:assembleDebug` при установленном Android SDK и заданном `ANDROID_HOME`.

Open the project in Android Studio or run `gradle :app:assembleDebug` with the Android SDK installed and `ANDROID_HOME` configured.

APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Лицензии / Licenses

Собственный код / Original code: Apache-2.0 (`LICENSE`).

Информационные материалы / Information materials: `DATA_LICENSES.md`, `LICENSES/CC-BY-4.0.txt`, `LICENSES/CC0-1.0.txt`.

Сторонние материалы / Third-party materials: `NOTICE`, `THIRD_PARTY_NOTICES.md`, `CONTENT_POLICY.md`, `SOURCES.md`.

Авторство / Credits: `AUTHORS.md`, `CONTRIBUTORS.md`, `CREDITS.md`.

Участие / Contributing: `CONTRIBUTING.md`.

Открытые лицензии применяются только к явно обозначенным материалам в пределах прав проекта. / Open licenses apply only to explicitly designated materials within the project's authority.

## 02.12.2026 — v0.9.3 Stage17: утверждённые POI

Основа Stage16, пакет Atlas_POI_Approved_Handoff_2026-12-02.zip. 593 решения: 591 категории (268 location, 178 needs_clarification, 105 service, 17 internal_movement, 10 merchant, 9 npc, 2 seaport, 2 transition), 2 служебные записи сохранены в источнике, исключены из интерактивного слоя и поиска. Пиктограммы пристаней и уточняемых точек сохранены. 449 активных переходов и 478 направлений без расширения; 34 пользовательски отложенных точки не активировать. POI 0.1.3, maps 0.1.1, infocenter 0.1.0, app 0.9.3. Ассортимент хранится в JSON с проверкой исходного объекта и хеша. Встроенной обратной связи нет: только прямое общение и форум игры, неиспользуемая заготовка удалена. Генератор tools/apply_approved_poi.py применяет утверждённые решения после Stage16/KoS и перед вычислением хешей и подписанием. Флаг --assortment-output создаёт каталог торговцев после успешной транзакции; на копии базы. Проверены свежая миграция и повторное применение, оба побайтно совпадают с текущей SQLite; JSON также совпадает. 10 standalone JVM-тестов повторно запущены успешно. Android-компиляция, устройство, внешнее подписанное обновление и визуальная приёмка не выполнены. Историческое состояние Stage17; последующие изменения отражены в реестре. Следующий приоритет: сборка APK и функциональные сценарии, не исследование новых переходов.

### Воспроизводимая генерация POI

На копии доверенной базы Stage16 после миграции KoS:

```sh
python tools/apply_approved_poi.py app/src/main/assets/content/atlas_content.sqlite
python tools/apply_approved_poi.py app/src/main/assets/content/atlas_content.sqlite --apply --assortment-output app/src/main/assets/catalog/approved_merchant_assortment.json
```

После изменения исходной базы заново вычислить SHA-256 и обновить доверенное поколение, не отключая проверку подписей. При несовпадении первичных данных операция прерывается. Генерация JSON выполняется после коммита SQLite; при сбое повторить на рабочей копии до упаковки.
