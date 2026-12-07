# bank-mobile

## Potrebno

Android Studio (Android SDK), Node 20.19+, Android telefon sa uključenim USB debugging-om, pokrenut
sistem (vidi glavni README).

## Prvo pokretanje

```bash
export JAVA_HOME="C:/Program Files/Android/Android Studio/jbr"
export ANDROID_HOME="$LOCALAPPDATA/Android/Sdk"
export PATH="$(cygpath "$ANDROID_HOME")/platform-tools:$PATH"
(cd bank/mobile && npm install)
```

## Pokretanje

Telefon je povezan kablom, a emulator nije pokrenut:

```bash
adb devices
adb reverse tcp:8443 tcp:8443
cd bank/mobile && EXPO_PUBLIC_BANK_URL=https://localhost:8443 npx expo run:android
```

Ako aplikacija prikaže grešku ili ekran „Development Build”, pokrenuti `adb reverse tcp:8081 tcp:8081` i
izabrati server `http://localhost:8081`.
