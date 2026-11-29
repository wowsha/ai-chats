# Repilot

An open-source, customizable AI chat app for talking with characters, inspired by Character.AI. Bring your own API key, choose any OpenAI-compatible provider, and build your own characters.

Built with Kotlin and Jetpack Compose for Android.

## Features

- **Bring your own key.** Works with any OpenAI-compatible provider. Presets are included for:
  - OpenAI
  - Groq
  - OpenRouter
  - Google Gemini
  - Anthropic
  - NVIDIA NIM
  - Custom (any OpenAI-compatible URL)
- **Model picker.** Fetch the model list from your provider and pick one.
- **Thinking control.** Choose Off, Low, Medium, or High. It appears only for models that support reasoning.
- **Characters.** Create characters with a name, profile picture, description, personality, greeting, example dialogue, and optional extra instructions.
- **Web research for existing characters.** For a real person or fictional character, Repilot searches the web once before the first reply and builds a brief so the model stays in character.
  - Uses DuckDuckGo by default. No key needed.
  - Optional Brave Search API key for better results.
- **Streaming replies.** Text appears as the model writes it, with a stop button. Replies keep arriving if you leave the chat.
- **Multiple chats per character.** Start a new chat, browse the history, rename chats, and delete chats or single messages. Long-press a message to copy, regenerate, or delete it.
- **Character card import.** Import `.png` or `.json` character cards (the common format used by SillyTavern, Chub and similar tools). Character.AI has no official export or API, so use a card exported with a community tool.
- **Global instructions.** An editable system prompt is sent with every chat. The default tells models to stay in character and never use em dashes, and dashes are also removed from replies automatically.
- **Local, encrypted storage.** Chats, characters, and settings live in a local database on your device. API keys are encrypted with the Android Keystore. Nothing is sent anywhere except the provider you chose.
- **Markdown.** Replies render headings, lists, quotes, code blocks, links, strikethrough, and nested bold and italic. `*actions*` show in italics.
- **Themes.** Strict black and white, in a white or dark version, or follow the system setting.

### Context, community and extras
- **Context window aware.** Chats are fitted to the model's real context window (fetched from the provider when it reports one, otherwise a guess you can override per provider). Near 80% Repilot summarizes older messages into memory notes and keeps the newest 8 word for word. A ring at the top of the chat shows how full the window is. Token counts are estimates (about 4 characters per token).
- **Nerd mode** (Settings): shows what research searches and finds, and tokens per second, estimated tokens and time to first word under each reply.
- **Community (optional).** Connect to a [Repilot server](https://github.com/wowsha/Repilot-server) to share characters, publish versions (pick any version, which opens a new chat), fork characters whose creators allow it, like characters and get "For you" suggestions in Explore. Chats are never uploaded. Only `https://` servers are accepted. Picking a different version changes the character text used by older chats with that character too.
- **Fonts** (Settings): Quicksand (default), Comfortaa, Inter, Serif or System. Bundled fonts are SIL OFL licensed.
- Empty send button continues the chat. Tap the logo for a surprise.
- Web research uses DuckDuckGo results and Wikipedia without a key, or Brave if you add a key.

## Download

Each build is attached as an artifact to the [Build Android](../../actions/workflows/android.yml) workflow. Open the latest successful run and download `repilot-debug-apk`.

## Build from source

Requirements:

- Android Studio (recent version), or JDK 17 and the Android SDK
- Gradle 8.9 (or let Android Studio handle it)

Open the project in Android Studio and run the `app` configuration, or build from the command line:

```bash
gradle :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/`.

## Project layout

```
app/src/main/java/com/wowsha/repilot/
  App.kt             navigation between screens
  Home.kt            character list
  CharacterEditor.kt create and edit characters
  Chat.kt            chat screen and message sending
  Settings.kt        theme, search key, providers
  Api.kt             OpenAI-compatible client (chat and model list)
  Search.kt          DuckDuckGo and Brave search
  Research.kt        builds character briefs from search results
  Repository.kt      all persistence (Room database, secret encryption, old-data import)
  Db.kt              Room tables and queries
  SecretBox.kt       Android Keystore encryption for API keys
  Store.kt           read-only importer for the old data.json format
  AppState.kt        what the screens show; changes are handed to the repository
  Generator.kt       runs and streams replies in the background
  Markdown.kt        Markdown parser and renderer
  Models.kt          data types and provider presets
  Theme.kt           light and dark colors
```

## Status

Early version. Android only for now. Known limitations:

- All chats are loaded into memory at startup, so extremely large histories use more memory and start slower. Writes are incremental.
- If you restore a backup on a new phone, API keys must be entered again, because the Keystore key does not move between devices.
- The thinking control uses model-name keywords to decide whether a model supports it.
- Anthropic and Gemini are reached through their OpenAI-compatible endpoints.
- The app has not been tested on every Android version and device.

Bug reports and feature requests are welcome in the issue tracker.

## Contributing

Pull requests are welcome. Keep changes focused, and make sure `gradle :app:testDebugUnitTest :app:assembleDebug` passes before opening one.

## License

MIT. See [LICENSE](LICENSE).
