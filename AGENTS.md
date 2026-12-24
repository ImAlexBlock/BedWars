# BedWars Project Agent Guidelines

## Build & Deploy

- Run unit tests:
  ```bash
  ./gradlew :BedWars:test
  ```
- Build the plugin jar (`BedWars-0.2.45-alex.1.jar`):
  ```bash
  BUILD_NUMBER=alex.1 ./gradlew :BedWars:test :BedWars:shadowJar
  ```
- Deploy the built jar to both the overlay and the local test server before testing:
  ```bash
  cp plugin/build/libs/BedWars-0.2.45-alex.1.jar overlays/plugins/BedWars-0.2.45-alex.1.jar
  cp plugin/build/libs/BedWars-0.2.45-alex.1.jar /Users/alexblock/Documents/Project/Plugins/BedWarsServer/plugins/BedWars-0.2.45-alex.1.jar
  ```

## Local Test Server

Do **not** use Gradle's `runPaperServer*` tasks for gameplay testing (they create a blank server without arena worlds). Use the dedicated local test server instead:

- Directory: `/Users/alexblock/Documents/Project/Plugins/BedWarsServer`
- Manual start:
  ```bash
  cd /Users/alexblock/Documents/Project/Plugins/BedWarsServer
  ./start.sh
  ```
- Persistent PTY service (OMP):
  - Service name: `bedwars-25565`
  - Command: `cd /Users/alexblock/Documents/Project/Plugins/BedWarsServer && exec ./start.sh`
  - Stop command: `o2ctl services stop bedwars-25565`
- Ready condition:
  - Port `25565` is listening (`online-mode=false`, offline test mode)
  - Server log prints `BedWars match arenas ready: 6`
