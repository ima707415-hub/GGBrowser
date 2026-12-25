# GG Браузер

Android-браузер от 777GDONLINE.

## Технологии
- Java + XML
- Android WebView
- minSdk 21 (Android 5.0+)
- compileSdk 36 / targetSdk 36
- Gradle 8.11.1, Android Gradle Plugin 8.10.1

## Уже есть в стартовой версии
- Открытие сайтов и поиск из адресной строки
- Назад, вперёд и обновление страницы
- Несколько вкладок и переключение между ними
- Сохранение закладок
- История посещений

## Сборка
Открой проект как Gradle-проект в Android Studio или совместимой среде и выполни:

```bash
gradle assembleDebug
```

APK появится в `app/build/outputs/apk/debug/`.

GitHub Actions автоматически собирает debug APK при push в ветку `main`. Готовый APK можно забрать из раздела Actions → последний запуск → Artifacts.

## Важно
Это начальная версия, а не готовый релиз. Загрузки и полноценный приватный режим ещё не реализованы. На Android 5.0+ возможности отображения сайтов зависят также от версии системного Android System WebView.
