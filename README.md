# RunAI

Android running app (Kotlin + Jetpack Compose). Orange-on-asphalt design with running-track and road backgrounds.

## Open and run
1. Install the latest Android Studio.
2. File > Open > select this `RunAI` folder. Let Gradle sync (needs internet). If asked to upgrade AGP/Gradle, you can accept.
3. Plug in a real phone with USB debugging on and press Run. (Emulator GPS is unreliable.)
4. In the app: Profile > paste a free Groq key (console.groq.com) and/or OpenRouter key (openrouter.ai) > Test AI connection.
5. Record tab > Start run. Allow location (Precise) and notifications.

## What is inside
- Record: foreground service, Fused Location (1 s), accuracy/jump/jitter filter, Kalman smoothing, Haversine distance, per-km splits, pause/resume, live route drawing.
- Voice: every km is spoken in Hindi (or English) with time and pace, plus an optional one-line AI motivation.
- AI: Groq first, OpenRouter fallback. Run analysis, load check, training plan, Indian diet plan, injury guidance, coach chat.
- Numbers (weekly load, calories, injury red flags) are calculated in code; AI only explains them.
- Home, history, run detail with splits, Profile with settings.

## Not included yet
- Segments and area leaderboards (needs a backend such as Supabase + PostGIS and login).
- Real map tiles (routes are drawn on a dark grid so no map key is needed).
