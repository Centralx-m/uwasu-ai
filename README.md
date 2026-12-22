Uwasu AI for Android
Uwasu is a Kotlin-based Android voice assistant with a futuristic interface, Hausa/English speech support, hands-free wake-word listening, local conversation memory, Android tools and a hybrid online/offline AI router.
Current version: 0.3.0
Current capabilities
Futuristic assistant dashboard with typed commands, voice input and quick actions.
Wake-word listening for “Uwasu” through an Android foreground microphone service. Microphone permission and Android foreground-service requirements apply; availability and reliability depend on the device's speech-recognition service.
Spoken replies using Android TextToSpeech. The current implementation uses the installed Android speech voice; it does not yet clone a user's voice.
Hybrid, online-only and offline-only AI modes.
Configurable online AI provider support. Provider API keys are encrypted using Android Keystore AES-GCM; never commit API keys to GitHub.
Local conversation memory and an offline command brain for supported commands such as date/time, saved notes, daily sales, opening apps, reading the screen and going back.
Optional Accessibility Service for supported screen-reading and UI actions, only after the user explicitly enables it in Android Settings.
Sound effects disabled on the app's message input field.
Important current limitations
Offline mode provides the implemented local command features; it is not a full offline generative model unless a compatible local model is separately integrated and configured.
Personal voice cloning is not included yet. A compatible voice-cloning engine and a voice sample with the speaker's consent are required.
A personal document knowledge library with automatic file-change indexing is planned, not yet implemented.
Social-media account integrations, comment publishing and private-message management are not included yet. Platform APIs, account authorization and each platform's policies determine what can be supported.
Phone actions and data access are limited to the Android permissions and tools currently implemented. Uwasu does not have unrestricted access to the phone.
Planned development
The following are roadmap goals, not claims about the current release:
Personal voice cloning with an authorized voice sample and a compatible Android/cloud inference engine.
A user-managed knowledge library that can import supported documents, detect updates, index content and answer questions offline after indexing.
Online research with source tracking and an option to save approved findings into the local knowledge library.
Expanded permission-based phone capabilities for contacts, calls, messages, notifications, files and calendar.
Authorized social-media integrations for drafting and, where platform APIs permit, publishing comments, posts and replies. Require user approval before external publication or sending messages.
Improved offline speech recognition and local AI model support.
Build
Open the repository in Android Studio or run gradle assembleDebug with JDK 17 and a compatible Gradle 8.13+ installation.
The debug APK is generated at app/build/outputs/apk/debug/app-debug.apk.
Configure online AI
Open Settings in Uwasu, choose a provider, enter its API key and save. Keep API keys private and never commit them to GitHub. Hybrid mode tries configured online providers and falls back to the local command brain if no provider is configured or online requests fail.
Permissions and privacy
Microphone: required for voice input and wake-word listening.
Notifications: used for the foreground listening notification on supported Android versions.
Contacts: supports contact lookup where implemented.
Internet: required for configured online AI providers.
Accessibility: optional; must be explicitly enabled by the user in Android Settings before supported screen-reading and UI actions can work.
Android may display its microphone privacy indicator while the microphone is active. Uwasu does not bypass Android permission prompts or privacy controls. Review permissions before enabling phone or account integrations.
