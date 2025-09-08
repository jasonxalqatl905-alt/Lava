@echo off
chcp 65001
title بناء لافا برجر - الإصدار النهائي

echo 📦 جاري البناء...
javac -d out/production/java --module-path "lib" --add-modules javafx.controls,javafx.fxml,javafx.graphics src/com/lavaburger/*.java

jar cfm out/artifacts/java.jar src/META-INF/MANIFEST.MF -C out/production/java .

echo 📂 تجهيز مجلد التوزيع...
mkdir dist 2>nul
copy out/artifacts/java.jar dist\
copy lib\*.jar dist\
(
echo @echo off
echo chcp 65001
echo title Lava Burger System
echo echo.
echo echo 🍔 جاري تشغيل النظام...
echo echo.
echo java --module-path "." --add-modules javafx.controls,javafx.fxml,javafx.graphics -jar java.jar
echo echo.
echo pause
) > dist\start.bat

echo ✅ البناء اكتمل بنجاح!
echo 📍 الملف النهائي: dist\java.jar
echo 🚀 للتشغيل: انقر نقراً مزدوجاً على dist\start.bat
pause