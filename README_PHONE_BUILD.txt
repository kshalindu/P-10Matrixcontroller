P10 MATRIX CONTROLLER — ANDROID APP

- Requests a connection to ESP32 Wi-Fi (SSID: ESP32, password: esp32pass).
- Android itself displays the Wi-Fi approval prompt; Android does not allow an app to silently join a network.
- Once approved, the app binds its traffic to that Wi-Fi network and opens http://192.168.4.1/.
- It loads the existing ESP32-hosted web interface. It does not change the ESP32 firmware.

BUILD
GitHub Actions builds the APK automatically when files are pushed to main, or when manually started from the Actions tab.
Open the latest successful workflow run, then download the artifact named P10-Matrix-Controller-APK.
The ZIP artifact contains app-debug.apk.

TEST
1. Power the ESP32 and confirm its ESP32 hotspot is broadcasting.
2. Open the app and tap CONNECT TO ESP32.
3. Approve Android's system Wi-Fi prompt.
4. The existing web controller should load.
