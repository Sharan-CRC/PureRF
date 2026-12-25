# PureAcoustic

The idea behind these projects—**PureGNSS**, **PureRF**, and **PureAcoustic**—comes from two things:

1. My love for computing hardware, networking infrastructure, and sensors, along with a need for digital independence—i.e., to be smart and capable enough to operate and understand the ins and outs of computer systems without relying on the internet or AI.
2. A desire to learn more about programming and signal processing, and to demonstrate how far we can push the boundaries of what people think their pocket computers are capable of.

To be clear, upwards of 90% of the programming for these applications was done by Gemini and Antigravity in Android Studio. I merely built the projects into APKs and made a few bug fixes here and there. I don't claim to know a whole lot about programming in Kotlin/JS, nor do I know much about signal processing (mainly used in PureAcoustic as a Fast Fourier Transform), but I know a good deal about Arduinos and computer hardware—and I am actively trying to learn so that one day I can build cool stuff like this on my own.


------------------------------------------------------------------------------------------------------------------------
**PureRF** is a mobile network analysis tool. It is able to display the current mobile network being used (5G/4G/3G) with specific details distinguishing between 4G+ LTE and 5G.
It has data readouts for several datapoints such as current downlink and uplink speeds, signal strength, total monthly data usage split over download and upload. The neighbors panel provides data about nearby cell towers.
The logs pane is perhaps the star of the show, it displays handover logs when your carrier switches you over to a different cell tower.

The application also has the ability to estimate the distance between the handset and cell tower when using a 4G network.

<img width="300" height="600" alt="Screenshot_20261225_215402_PureRF" src="https://github.com/user-attachments/assets/b68716ab-da09-4d87-b731-ac2f56fcf065" />
<img width="300" height="600" alt="Screenshot_20261225_215406_PureRF" src="https://github.com/user-attachments/assets/0b7b2480-eadb-4176-91b2-783ceacdd8e8" />
<img width="300" height="600" alt="Screenshot_20261225_215409_PureRF" src="https://github.com/user-attachments/assets/ed666c14-528a-4923-bb8b-36b6e0556433" />





---
## Tech Stack & Structure

Language & UI: Kotlin, Jetpack Compose, Material 3

Build System: Gradle Kotlin DSL (build.gradle.kts, settings.gradle.kts, libs.versions.toml)

Architecture:

data/ — models, sensor telemetry, android exposes a lot of data the common user never gets to see for mobile networks
service/ — background tracking service

ui/ — theme and individual readout panes

Android Hardware APIs: Onboard mobile radios used (no external servers or internet required for live telemetry)
## Install or Build

### Option 1: Download the APK (Easiest)
1. Go to the **Releases** section on the right side of this GitHub page.
2. Download the latest `.apk` file onto your Android phone.
3. Open the file to install it (you may need to allow **Install from unknown sources** for your browser or file manager).

### Option 2: Build It Yourself
1. Clone or download this repository:
   ```bash
   git clone [https://github.com/Sharan-CRC/PureRF.git](https://github.com/Sharan-CRC/PureRF.git)



