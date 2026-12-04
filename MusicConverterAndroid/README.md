# Crate (Android)

Paste a YouTube playlist link -> every song is converted to MP3 and saved in **Music/MusicConverter**
with title, artist, album artist, album, genre, cover art and lyrics already embedded.
Built to read correctly in **Poweramp** (and any player that reads ID3 tags).

## Build the debug APK (GitHub Actions)
1. Upload the *contents* of this folder to a GitHub repo (the `.github` folder must come along).
2. Actions tab -> "Build debug APK" -> Run workflow (it also runs on every push).
3. Download the `MusicConverter-debug-apk` artifact, unzip it, install `app-debug.apk`.

Local alternative: open the folder in Android Studio, or `gradle wrapper && ./gradlew assembleDebug`.
Debug builds are signed automatically with the standard Android debug key.

## The interface
A record-pressing-plant theme:
- **Turntable** - a vinyl record spins while songs are processed; the tonearm lowers onto it and travels
  inwards as the job progresses. The current song's cover art is the record's label and tints the screen.
- **Find -> Match -> Press** stepper shows which stage you are in.
- **The crate** - each song is a sleeve with a live progress ring, a check when done, and the reason if it failed.
- **Presses (1-4)** - how many songs are converted at the same time (default 3).
- **Receipt** - when a run finishes you get confetti and counted-up totals (songs, synced/plain lyrics, skipped, failed).

## Speed
- Several songs convert at once ("presses"); more presses = faster, but a warmer phone.
- A song's cover art and lyrics are fetched *while its audio downloads*, not after.
- Artist/cover matching runs three lookups at once (spaced to respect the services' rate limits).
- No more fixed pause between songs; stalled connections time out after 20 s; videos that can never
  work (private, removed, age-restricted, region-locked) are not retried.
- Each finished song shows how long it took; the hero shows an estimated time remaining.

## When YouTube refuses a song
yt-dlp is tried three ways (default, "android" client, "android_vr" client). The reason is shown in plain
words under the song. Failed songs are never marked as done, so the main button becomes **RETRY FAILED (n)**
and only retries those. Tap "Update yt-dlp" in the menu first - most fixes arrive that way.

## What happens to each playlist
1. **Find** - yt-dlp lists the songs.
2. **Match** - each song is looked up on Deezer (then iTunes) for the real artist, title, album,
   genre and cover art. Only confident matches are used; the rest are marked "Check match".
3. **Press** - audio is downloaded and converted to 192 kbps MP3.
4. **Tag** - ID3v2.3 (UTF-16): title, artist, album artist, album, genre, cover (APIC), lyrics (USLT).
5. **Lyrics** - from LRCLIB. If the MP3 is the same length as the lyrics' track (+-3 s) they are
   embedded **timed** (`[mm:ss.xx]` lines, which Poweramp scrolls in sync); otherwise as plain text.

Tap any song to correct title / artist / album / genre / cover. "Edit all" changes everything at once.

## Poweramp
- Add `Music/MusicConverter` to Poweramp's music folders and let it scan.
- If a song shows no lyrics right away, rescan the library in Poweramp.
- Artist and genre are written as a single value (Poweramp splits multi-value tags on `;` and `//`);
  album artist is set so an album stays together.

## Tests (no Android SDK needed)
`bash tests/run_all.sh` runs: a static analysis of the Kotlin, ~300 unit tests of the Java core,
and real-MP3 tests (ffmpeg builds files, the code tags them, ffprobe reads them back, audio is
checked bit-for-bit). Needs a JDK and ffmpeg.

## Layout
- `app/src/main/java/.../core/*.java` - pure Java, unit-tested: ID3 writer, MP3 length reader, LRC parser,
  match scoring, lyrics chooser, file names, yt-dlp error reader, progress/ETA maths
- `app/src/main/java/.../*.kt` - app: UI (Compose: Theme, Turntable, Components, Dialogs, MainScreen),
  yt-dlp engine, parallel converter, network lookups, MediaStore saving


## Crate Player (integrated)
The app now includes a local music player alongside the original playlist converter.

- Library scanning uses Android MediaStore and the `READ_MEDIA_AUDIO` runtime permission.
- Playback uses Media3 ExoPlayer hosted in `CratePlaybackService` / `MediaSessionService`, supporting background playback and system media controls.
- The library has Songs, Albums, Artists, Playlists and Favourites views, search, play-all, queue-add and favourite actions.
- The now-playing screen provides seek, previous/next, shuffle and repeat controls.
- The queue screen allows tracks to be removed.
- Playlists and favourites are stored in app-private SharedPreferences.
- The equalizer screen attaches Android's platform Equalizer effect to the active ExoPlayer audio session when the device exposes it.
- A compact player appears while browsing the converter/library.

### Player implementation notes
The player scans audio indexed by Android MediaStore. Converted output is discovered after Android's media scanner indexes it; existing converter output/tagging behavior remains unchanged. Audio files are not copied into a second library.

The equalizer depends on the Android device's audio-effect implementation and may be unavailable on some devices. It is not a software DSP equalizer.

### Build
Open the `MusicConverter` directory in Android Studio and sync Gradle. The project targets SDK 35, uses Java 17, and requires the Android SDK platform 35. Run `./gradlew assembleDebug` to build the debug APK.


## Validation performed for the integrated player archive
- Existing repository static Kotlin checks: 0 errors, 0 warnings.
- Existing Java core tests: 298 passed, 0 failed.
- Existing MP3 integration tests: 43 passed, 0 failed.
- An Android Gradle compilation was not run in this environment because the supplied archive does not include the Gradle wrapper JAR/scripts and no local Gradle installation or Android SDK is available. Open the project in Android Studio, sync dependencies, and run `:app:assembleDebug` to perform the device-build validation.

## Scope and platform notes
This is a substantial integrated local-player implementation, not a claim of complete feature parity with Poweramp. It includes local library browsing, search, album/artist grouping, playlists, favourites, queue operations, Media3 background playback, transport controls, shuffle/repeat, artwork and a device Equalizer bridge. The equalizer is provided by Android's platform audio-effect implementation, so supported bands and availability vary by device. Advanced DSP, ReplayGain, crossfade, gapless tuning, lyrics display and queue restoration after process death remain future enhancements.
