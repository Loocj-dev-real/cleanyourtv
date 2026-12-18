# VN TV Upgrade theme: `vn-mytv-first`

Theme for the [VN TV Upgrade fork](../../README.md#vn-tv-upgrade-fork), tested on
**MyTV SmartBox 2ATV (Amlogic S805X, 1 GB RAM), Android TV** and on TCL G13 (Android TV 14) with
the fork launcher 3.8 (`versionCode` 17, default applicationId `com.gathin.tvhome`).

## Build and install the fork launcher

Build from source at tag `vn-tv-upgrade-v3.8`:

```bash
git clone --branch vn-tv-upgrade-v3.8 --depth 1 https://github.com/Loocj-dev-real/cleanyourtv.git
cd cleanyourtv/launcher
./gradlew --no-daemon assembleRelease
```

Install it with the repository's Home guard, or overwrite an existing `com.gathin.tvhome` install
with the same signing key:

```bash
TV_HOST=<tv ip> launcher/build-and-install.sh
```

For a side-by-side install, use a distinct applicationId:
`LAUNCHER_APPLICATION_ID=com.gathin.tvhome.vn TV_HOST=<tv ip> launcher/build-and-install.sh`,
or `./gradlew --no-daemon assembleRelease -PlauncherApplicationId=com.gathin.tvhome.vn`. The Java
classes remain in `com.gathin.tvhome`; the theme provider authority follows the applicationId.
The full manifest permission/service audit and install notes are in the
[fork README](../../README.md#manifest-audit-permissions-services-and-components).

## Push the theme

With the launcher installed and the fork checked out:

```bash
TV_HOST=<tv ip> tools/theme.sh themes/vn-mytv-first
```

`tools/theme.sh` writes `config.json` through the launcher's `ThemeProvider` and restarts Home.

## Screenshot

[`screenshot.jpg`](screenshot.jpg) is a 1280×720 JPEG captured from Home on a TCL G13
(Android TV 14) with this theme pushed and the fork launcher 3.8 installed. The primary tested
device for the fork is the MyTV SmartBox 2ATV (Amlogic S805X, 1 GB RAM), Android TV.

## What the theme sets

- Locale `vi` (Vietnamese), 5 columns and 0 rows below the dock; filled dock with MyTV, YouTube
  and the configured channel shortcut apps; dock title and glass/even dock padding at 75% opacity.
- Wallpaper on (`wallpaper: true`), dark background `#090C14`, cinema home at scrim 80 / art 40,
  sky intensity 15, horizon glow style, app glow, advanced effects, and focus overshoot off.
- Inputs pill, library button and library/inputs pills enabled, icon-only buttons, Wi-Fi status
  colour and warnings.
- Lunar date in UTC+7 with the date on its own line under the clock (`date_below_clock`), stats
  enabled, idle clock after 5 minutes, Back opens clock, clock wallpaper with dim 35.
- Settings key `83` (`settings_key_keycodes`), settings key/button panels, volume-pauses filter and
  `restore_key_services`.
- **Optional weather:** this theme turns on `weather_enabled` for `TP. Hồ Chí Minh`
  (lat `10.8231`, lon `106.6297`). Weather is optional and off by default at launcher level
  (`weather_enabled=false` in `config.xml`), and uses the Open-Meteo service over `INTERNET` only.
  Change the city or units in Launcher settings (Weather picker), or override the keys in another
  theme/config.
- **Permissions/services this theme needs:** the fork adds `INTERNET` for Open-Meteo weather,
  `KILL_BACKGROUND_PROCESSES` for RAM Boost/single-app cleanup and `SCHEDULE_EXACT_ALARM` for Pro
  schedules; its `WeatherActivity` and `ProAlarmReceiver` components are described in the manifest
  audit in the root README. No new service is declared by the fork; `HomeKeyService` is the
  upstream opt-in accessibility helper used for Pro overlays.
