<h1>
    <img src="./docs/img/icon.png" width="100" alt="App Icon" align="right"/>
    Bell
</h1>

> **Unofficial development fork.** This branch contains experimental device-library and player-visual changes for review, testing, and contribution. It is not an official Bell release.

<a href="https://github.com/6xingyv/bell/stargazers">
    <img src="https://img.shields.io/github/stars/6xingyv/bell?style=social" alt="Stars">
</a>
<a href="https://github.com/6xingyv/bell/releases/latest">
    <img src="https://img.shields.io/badge/Releases-Github-white.svg" alt="Github Releases">
</a>
<a href="https://t.me/mocha_pot">
    <img src="https://img.shields.io/badge/Telegram-Community-blue?logo=telegram" alt="Telegram">
</a>

The music client, for your personal media servers.

## 👓 Screenshots

<p>
  <img src="./docs/img/screenshots/home-phone.png" width="185" alt="Music recommendations and recently played albums on Home">
  <img src="./docs/img/screenshots/library-phone.png" width="185" alt="Library with pinned and recently added albums">
  <img src="./docs/img/screenshots/search-phone.png" width="185" alt="Search browse screen with genre cards">
  <img src="./docs/img/screenshots/album-phone.png" width="185" alt="Harvest Moon album details">
</p>
<p>
  <img src="./docs/img/screenshots/album-artists-phone.png" width="185" alt="Artist submenu for a track with two performers">
  <img src="./docs/img/screenshots/now-playing-phone.png" width="185" alt="Now Playing with album artwork">
  <img src="./docs/img/screenshots/lyrics-phone.png" width="185" alt="Word-synced lyrics on a phone">
  <img src="./docs/img/screenshots/audio-output-phone.png" width="185" alt="Audio output selection with Listen Together">
</p>

<img src="./docs/img/screenshots/lyrics-tablet-landscape.png" width="755" alt="Now Playing and word-synced lyrics side by side on a landscape tablet">

## 📄 License

This project is licensed under [Mocha License 1.0](./LICENSE).

You are free to use, study, modify, and redistribute the unmodified software, as well as develop independent extensions. Public distribution of modified releases and monetization of the software require separate authorization.

## 🤝 Contributing

Contributions are welcome! Please see our [Contributing Guidelines](./CONTRIBUTING.md).

[![Translation progress](https://locus.mocharealm.com/api/projects/7b4dcb35025a4126/progress.svg)](https://locus.mocharealm.com/p/7b4dcb35025a4126)

Plus, you can help translate this project on [Locus](https://locus.mocharealm.com/p/7b4dcb35025a4126).

If you find this project useful, consider sponsoring its continued development.

## 🧑‍💻 Dev, Build

To build Bell, run these commands after clone the repository:

```sh
git submodule update --init vendor/Glasmio vendor/licenser
git submodule update --init --recursive vendor/foundation-audio
bash gradle/setup-androidx.sh

export PROJECT_PREFIX=":compose:ui:ui"
export ALLOW_MISSING_PROJECTS=true
export ALLOW_PUBLIC_REPOS=true
export USE_ANDROIDX_REMOTE_BUILD_CACHE=false
export GRADLE_PLUGIN_VERSION=9.4.1
export OUT_DIR="$(pwd)/build/androidx"
./gradlew -Pandroidx.constraints=false :android-app:assembleDebug
```

Set `ANDROID_HOME` to an installed Android SDK with NDK `27.0.12077973` for
AndroidX.

See the [versioning guide](./docs/versioning.md) before preparing a release.

On Linux and macOS, set `COMPOSE_DESKTOP_GITHUB_BUILD=true` to use that
SDK in place of the AOSP prebuilts checkout.
