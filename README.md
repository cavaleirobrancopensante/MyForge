# MyForge

My own copy of [Forge](https://github.com/Card-Forge/forge), to play with, change and improve.
Forge is made by the Card-Forge community and licensed under the GPL-3.0 (see [LICENSE](LICENSE)); this copy keeps that license and the full history.

## Play in your browser

**[Play MyForge](https://codespaces.new/cavaleirobrancopensante/MyForge?quickstart=1)**

Sign in to GitHub, then press the green button. The game opens in a new tab. Use the same link each time to come back to your saves.

- Keep the Codespace tab open while you play. Progress is saved as you go, but a match in progress is lost if the Codespace stops.
- All your devices count as the same player, so you can start a match on a PC and go on with it on a phone.
- The **Tavern**, under Play with AI, offers draft and sealed events to enter for gold.
- **My saves**, in the game's menu, downloads a copy of your decks and progress, or restores one.
- It runs on your own GitHub account's free Codespaces hours. Stop it at [github.com/codespaces](https://github.com/codespaces) when you finish, to save hours.

## Play on Android

**[Download MyForge.apk](https://github.com/cavaleirobrancopensante/MyForge/releases/download/android-latest/MyForge.apk)** and open it on your phone. This version has Adventure mode.

- It needs Android 8 or newer. On the first start it downloads about 190 MB of game files, so use wifi and keep the app open until it is done.
- It installs beside the official Forge as its own app, called MyForge, with its own saves.
- It offers new versions by itself when it starts.

## What we changed

Every change to the game is listed in the [change log](CHANGELOG.md).

## Updating from Forge

To bring in the newest Forge changes:

```
git remote add upstream https://github.com/Card-Forge/forge   # first time only
git fetch upstream master
git merge upstream/master
```

The original Forge README follows.

---

# ⚔️  Forge: The Magic: The Gathering Rules Engine

Join the **Forge community** on [Discord](https://discord.gg/HcPJNyD66a)!

[![Test build](https://github.com/Card-Forge/forge/actions/workflows/test-build.yaml/badge.svg)](https://github.com/Card-Forge/forge/actions/workflows/test-build.yaml)

---

## ✨ Introduction
**Forge** is a dynamic and open-source **Rules Engine** tailored for **Magic: The Gathering** enthusiasts. Developed by a community of passionate programmers, Forge allows players to explore the rich universe of MTG through a flexible, engaging platform. 

**Note:** Forge operates independently and is not affiliated with Wizards of the Coast.

---

## 🌟 Key Features
- **🌐 Cross-Platform Support:** Play on **Windows, Mac, Linux,** and **Android**.
- **🔧 Extensible Architecture:** Built in **Java**, Forge encourages developers to contribute by adding features and cards.
- **🎮 Versatile Gameplay:** Dive into single-player modes or challenge opponents online!

---

## 🛠️ Installation Steps

### 📥 Desktop
1. **Latest Releases:** Download the latest version [here](https://github.com/Card-Forge/forge/releases/latest).
2. **Snapshot Build:** For the latest development version, download `forge-launcher.jar` from our [Snapshot Build](https://github.com/Card-Forge/forge/releases/tag/daily-snapshots) and run it. The Forge Launcher installs, updates and starts Forge.
   - To install without the launcher, use the `forge-installer` jar or tarball from the same page. Extract the tarball to a new folder to prevent version conflicts.
3. **User Data Management:** Previous players’ data is preserved during upgrades.
4. **Java Requirement:** Ensure you have **Java 17 or later** installed.

### 📱 Android
- _(Note: **Android 8** is the minimum requirement with at least **6GB RAM** to run smoothly. You need to enable **"Install unknown apps"** for Forge to initialize and update itself)_
- Download the **APK** from the [Snapshot Build](https://github.com/Card-Forge/forge/releases/tag/daily-snapshots). On the first launch, Forge will automatically download all necessary assets.

### 📱 iOS (early stage)
- Build the **IPA** according to Wiki
- No jailbreak needed, only developer mode and iOS 16-27
- Connect your device to a PC to self-sign and upload the app file, multiple tools exist e.g. [Sideloadly](https://sideloadly.io)

---

## 🎮 Modes of Play
Forge offers various exciting gameplay options:

### 🌍 Adventure Mode
Embark on a thrilling single-player journey where you can:
- Explore an overworld map.
- Challenge diverse AI opponents.
- Collect cards and items to boost your abilities.

<img width="1282" height="752" alt="Shandalar World" src="https://github.com/user-attachments/assets/9af31471-d688-442f-9418-9807d8635b72" />

### 🔍 Quest Mode
Engage in focused gameplay without the overworld exploration—perfect for quick sessions!

<img width="1282" height="752" alt="Quest Duels" src="https://github.com/user-attachments/assets/b9613b1c-e8c3-4320-8044-6922c519aad4" />

### 🤖 AI Formats
Test your skills against AI in multiple formats:
- **Sealed**
- **Draft**
- **Commander**
- **Cube**

For comprehensive gameplay instructions, visit our [User Guide](https://github.com/Card-Forge/forge/wiki/User-Guide).

<img width="1282" height="752" alt="Sealed" src="https://github.com/user-attachments/assets/ae603dbd-4421-4753-a333-87cb0a28d772" />

---

## 💬 Support & Community
Need help? Join our vibrant Discord community! 
- 📜 Read the **#rules** and explore the **FAQ**.
- ❓ Ask your questions in the **#help** channel for assistance.

---

## 🤝 Contributing to Forge
We love community contributions! Interested in helping? Check out our [Contributing Guidelines](CONTRIBUTING.md) for details on how to get started.

---

## ℹ️ About Forge
Forge aims to deliver an immersive and customizable Magic: The Gathering experience for fans around the world. 

### 📊 Repository Statistics

| Metric         | Count                                                       |
|----------------|-------------------------------------------------------------|
| **⭐ Stars:**   | [![GitHub stars](https://img.shields.io/github/stars/Card-Forge/forge?style=flat-square)](https://github.com/Card-Forge/forge/stargazers) |
| **🍴 Forks:**   | [![GitHub forks](https://img.shields.io/github/forks/Card-Forge/forge?style=flat-square)](https://github.com/Card-Forge/forge/network) |
| **👥 Contributors:** | [![GitHub contributors](https://img.shields.io/github/contributors/Card-Forge/forge?style=flat-square)](https://github.com/Card-Forge/forge/graphs/contributors) |

---

**📄 License:** [GPL-3.0](LICENSE)
<div align="center" style="display: flex; align-items: center; justify-content: center;">
    <div style="margin-left: auto;">
        <a href="#top">
            <img src="https://img.shields.io/badge/Back%20to%20Top-000000?style=for-the-badge&logo=github&logoColor=white" alt="Back to Top">
        </a>
    </div>
</div>
