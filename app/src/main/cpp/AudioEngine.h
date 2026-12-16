#pragma once

#include <oboe/Oboe.h>
#include <memory>
#include <vector>
#include <mutex>
#include <atomic>

namespace musicdaw {

/**
 * AudioTrack representa uma faixa de áudio ou MIDI no projeto.
 * Mantém buffers de áudio e metadados de reprodução.
 */
struct AudioTrack {
    int32_t id = -1;
    std::string name;
    bool isMidi = false;
    bool isArmed = false;
    bool isMuted = false;
    bool isSoloed = false;
    float volume = 1.0f;
    float pan = 0.0f; // -1.0 (L) to 1.0 (R)

    // Audio buffer (para tracks de áudio)
    std::vector<float> buffer; // Interleaved stereo
    int64_t bufferFrames = 0;
    int sampleRate = 48000;

    // MIDI events (para tracks MIDI)
    struct MidiEvent {
        int64_t framePosition;
        uint8_t status;
        uint8_t data1;
        uint8_t data2;
    };
    std::vector<MidiEvent> midiEvents;

    // Playback state
    int64_t readHead = 0;
    bool isPlaying = false;
};

/**
 * AudioEngine - Core de áudio em tempo real usando Oboe.
 *
 * Threading model:
 * - Audio thread (callback): render() - NÃO FAZER ALLOCS/LOCKS AQUI
 * - Main thread: start/stop, add/remove tracks, seek
 * - UI thread: state observation via callbacks
 */
class AudioEngine : public oboe::AudioStreamCallback {
public:
    AudioEngine();
    ~AudioEngine();

    // Non-copyable, non-movable
    AudioEngine(const AudioEngine&) = delete;
    AudioEngine& operator=(const AudioEngine&) = delete;

    // ============ Lifecycle ============
    /**
     * Inicializa o stream de áudio.
     * @param sampleRate Taxa de amostragem (padrão 48000)
     * @param framesPerCallback Tamanho do buffer (0 = auto)
     * @return true se sucesso
     */
    bool initialize(int32_t sampleRate = 48000, int32_t framesPerCallback = 0);

    /** Para e libera o stream de áudio. */
    void shutdown();

    /** @return true se o stream está ativo. */
    bool isRunning() const { return mStream != nullptr; }

    // ============ Transport ============
    void play();
    void pause();
    void stop(); // Para e zera playhead
    void setPlayhead(int64_t framePosition);
    int64_t getPlayhead() const { return mGlobalPlayhead.load(); }
    double getCurrentTimeSeconds() const;

    // ============ Track Management ============
    /** Adiciona track de áudio. Retorna track ID. */
    int32_t addAudioTrack(const std::string& name);

    /** Adiciona track MIDI. Retorna track ID. */
    int32_t addMidiTrack(const std::string& name);

    /** Remove track pelo ID. */
    void removeTrack(int32_t trackId);

    /** @return Ponteiro para track (válido enquanto engine rodar). */
    AudioTrack* getTrack(int32_t trackId);

    /** @return Lista de todos os track IDs. */
    std::vector<int32_t> getTrackIds() const;

    // ============ Audio Track Operations ============
    /**
     * Carrega áudio em um track (substitui buffer).
     * Thread-safe: copia dados, não bloqueia audio thread.
     */
    bool loadAudioToTrack(int32_t trackId, const float* data, int64_t frames, int channels, int sampleRate);

    /** Grava áudio do input para o track (overdub ou replace). */
    void startRecording(int32_t trackId, bool overdub = false);
    void stopRecording(int32_t trackId);

    // ============ Mixer ============
    void setTrackVolume(int32_t trackId, float volume); // 0.0 - 1.0
    void setTrackPan(int32_t trackId, float pan);       // -1.0 - 1.0
    void setTrackMute(int32_t trackId, bool muted);
    void setTrackSolo(int32_t trackId, bool soloed);
    void setTrackArm(int32_t trackId, bool armed);
    void setMasterVolume(float volume); // 0.0 - 1.0

    // ============ Tempo/Time ============
    void setTempo(double bpm);
    double getTempo() const { return mTempo; }
    void setTimeSignature(int numerator, int denominator);
    int64_t framesToSamples(int64_t frames) const;

    // ============ Callbacks (called from audio thread - KEEP LIGHT) ============
    using AudioCallback = std::function<void(float* output, int32_t numFrames)>;
    void setProcessCallback(AudioCallback callback) { mProcessCallback = std::move(callback); }

    // ============ Oboe AudioStreamCallback ============
    oboe::DataCallbackResult onAudioReady(oboe::AudioStream* audioStream, void* audioData, int32_t numFrames) override;
    void onErrorBeforeClose(oboe::AudioStream* audioStream, oboe::Result error) override;
    void onErrorAfterClose(oboe::AudioStream* audioStream, oboe::Result error) override;

private:
    // ============ Internal Mixing ============
    void renderAudio(float* output, int32_t numFrames);
    void renderTrack(AudioTrack& track, float* output, int32_t numFrames, int64_t globalFrame);
    void applyPan(float* buffer, int32_t numFrames, float pan);
    void applyVolume(float* buffer, int32_t numFrames, float volume);
    void mixBuffers(float* dest, const float* src, int32_t numFrames, float gain);

    // ============ Recording ============
    void processRecording(float* inputBuffer, int32_t numFrames);

    // ============ State ============
    std::shared_ptr<oboe::AudioStream> mStream;
    std::atomic<bool> mIsPlaying{false};
    std::atomic<int64_t> mGlobalPlayhead{0};
    std::atomic<double> mTempo{120.0};
    std::atomic<int> mTimeSigNum{4};
    std::atomic<int> mTimeSigDen{4};
    std::atomic<float> mMasterVolume{1.0f};

    // Tracks protegidos por mutex (acesso main/UI thread)
    mutable std::mutex mTracksMutex;
    std::vector<std::unique_ptr<AudioTrack>> mTracks;
    int32_t mNextTrackId = 0;

    // Recording state
    struct RecordingState {
        int32_t trackId = -1;
        bool overdub = false;
        int64_t startFrame = 0;
    };
    std::atomic<RecordingState*> mRecordingState{nullptr};

    // Callbacks
    AudioCallback mProcessCallback;

    // Sample rate do stream
    int32_t mSampleRate = 48000;
    int32_t mFramesPerCallback = 0;
};

} // namespace musicdaw