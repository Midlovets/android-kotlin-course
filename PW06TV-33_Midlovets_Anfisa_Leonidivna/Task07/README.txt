PW06 — завдання 27: збірка та підпис релізного застосунку.

Це готовий Android-проєкт із launcher-екраном, модулями завдань 21–24 і 26, manifest,
R8 та варіантами dev/prod. Відкрийте цю папку в Android Studio.

Для власного підпису:
  1. Запустіть scripts\\make_keystore.bat.
  2. Скопіюйте keystore.properties.example у keystore.properties та вкажіть паролі.
  3. Запустіть scripts\\build_release.bat.

Без keystore.properties реліз буде підписаний debug-ключем лише для перевірки. Не додавайте
keystore.properties або файл ключа до Git. APK та AAB з’являться в app/build/outputs.
Інструкції перевірки й тестування на пристроях див. у docs/RELEASE_GUIDE.md.
