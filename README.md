# MusicDAW - Professional Mobile DAW for Android

## 🎯 Visão Geral
DAW completo para Android (Kotlin + Jetpack Compose) com:
- Multi-track audio/MIDI recording & playback
- Piano roll editor
- Mixer com efeitos (EQ, Compressor, Reverb, Delay)
- Sample browser & sampler
- Project save/load (JSON + audio files)
- Export to WAV/MP3

## 📦 Tech Stack
| Camada | Tecnologia |
|--------|------------|
| UI | Jetpack Compose + Material 3 |
| Audio Engine | **Oboe** (C++ via JNI) - baixa latência |
| MIDI | Android MIDI API + custom sequencer |
| Arquitetura | Clean Architecture + MVVM + StateFlow |
| DI | Hilt |
| Persistência | Room (metadados) + arquivos de áudio |
| Background | WorkManager (export/render) |

## 🗓️ Roadmap em Fases

### Fase 1: Foundation (Semanas 1-3) ✅ **COMECE AQUI**
- [x] Setup do projeto + Hilt + Room + Navigation
- [x] Audio Engine básico (Oboe) - play/stop/seek
- [x] Track model (audio/MIDI) + Project repository
- [x] UI: Project list, create project, transport bar

### Fase 2: Core DAW (Semanas 4-8)
- [ ] Multi-track timeline view (Compose Canvas)
- [ ] Audio recording (Microfone + monitoramento)
- [ ] MIDI recording (teclado virtual + controlador externo)
- [ ] Piano roll editor (notas, velocity, quantize)
- [ ] Basic mixer (volume, pan, mute, solo)

### Fase 3: Effects & Processing (Semanas 9-12)
- [ ] Effect chain per track (EQ, Compressor, Reverb, Delay)
- [ ] Send/Return buses
- [ ] Master channel + limiter
- [ ] Freeze/bounce tracks

### Fase 4: Advanced Features (Semanas 13-16)
- [ ] Sampler / Slicer (chop samples, map to pads)
- [ ] Automation lanes (volume, pan, params)
- [ ] Tempo map + time signature changes
- [ ] Audio stretch/pitch (Elastique/Serato or custom)

### Fase 5: Polish & Ship (Semanas 17-20)
- [ ] Project templates + demo projects
- [ ] Export WAV/MP3 (background render)
- [ ] Cloud sync (opcional)
- [ ] Tutorial interativo + onboarding
- [ ] Play Store release

---

## 🚀 Quick Start

```bash
# 1. Clone e abra no Android Studio (Koala+)
# 2. Sync Gradle
# 3. Run no device físico (emulador não tem áudio baixo latency)

# Requisitos:
# - Android Studio Ladybug | 2024.2.1+
# - JDK 21
# - Android SDK 34+
# - Device com Android 8.0+ (API 26) para Oboe/AAudio
```

---

## 📁 Estrutura do Projeto

```
MusicDAW/
├── app/                          # Módulo principal
│   ├── src/main/
│   │   ├── cpp/                  # Oboe Audio Engine (C++)
│   │   │   ├── AudioEngine.cpp
│   │   │   ├── AudioEngine.h
│   │   │   ├── CMakeLists.txt
│   │   │   └── oboe/             # Submódulo Oboe
│   │   ├── java/com/musicdaw/
│   │   │   ├── data/             # Repository, Room, DTOs
│   │   │   ├── domain/           # Use cases, Models
│   │   │   ├── presentation/     # ViewModels, UI State
│   │   │   ├── ui/               # Compose Screens/Components
│   │   │   ├── di/               # Hilt Modules
│   │   │   └── MusicDawApplication.kt
│   │   └── res/
│   └── build.gradle.kts
├── gradle/
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties
```

---

## ⚠️ Dicas Cruciais para Iniciante

1. **Teste SEMPRE em device físico** — emulador tem latência alta, sem AAudio
2. **Oboe é C++** — você vai mexer pouco nele; use a API Kotlin wrapper
3. **AudioThread ≠ UI Thread** — nunca faça I/O ou lock na thread de áudio
4. **Sample Rate** — fixe em 48kHz (padrão Android pro)
5. **Buffer Size** — Oboe te dá o optimal; não force valores pequenos

---

## 📚 Recursos de Estudo

| Tópico | Link |
|--------|------|
| Oboe Getting Started | https://github.com/google/oboe |
| Android Audio Latency | https://developer.android.com/ndk/guides/audio |
| Jetpack Compose | https://developer.android.com/compose |
| Hilt DI | https://dagger.dev/hilt |
| Room Database | https://developer.android.com/training/data-storage/room |
| MIDI on Android | https://developer.android.com/jetpack/androidx/releases/midi |

---

## 🤝 Próximos Passos

1. **Abra o projeto no Android Studio** e rode no seu celular
2. **Estude `AudioEngine.kt`** — é a ponte Kotlin ↔ C++
3. **Implemente `TrackRepository`** — salve/carregue projetos
4. **Construa a `TimelineScreen`** — comece simples: retângulos arrastáveis

> **Dica de ouro**: Comece fazendo um **Loop Station simples** (4 tracks, 4 bars, loop). Valide o audio engine. Depois evolua para DAW completo.

---

*Gerado com Claude Code — arquitetura base para você evoluir.*