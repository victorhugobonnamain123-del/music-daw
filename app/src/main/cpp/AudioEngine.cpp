#include "AudioEngine.h"
#include <oboe/Oboe.h>
#include <algorithm>
#include <cmath>
#include <android/log.h>

#define LOG_TAG "MusicDAW_AudioEngine"
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace musicdaw {

// ============ Helpers ============
static constexpr float kPanLaw = 0.70710678118f; // -3dB center (constant power)

inline float dbToGain(float db) {
    return std::pow(10.0f, db / 20.0f);
}

inline float gainToDb(float gain) {
    return gain > 0.0f ? 20.0f * std::log10(gain) : -96.0f;
}

// ============ AudioEngine Implementation ============

AudioEngine::AudioEngine() {
    LOGD("AudioEngine constructed");
}

AudioEngine::~AudioEngine() {
    shutdown();
    LOGD("AudioEngine destroyed");
}

bool AudioEngine::initialize(int32_t sampleRate, int32_t framesPerCallback) {
    if (mStream) {
        LOGD("Already initialized");
        return true;
    }

    mSampleRate = sampleRate;

    oboe::AudioStreamBuilder builder;
    builder.setDirection(oboe::Direction::Output)
           .setPerformanceMode(oboe::PerformanceMode::LowLatency)
           .setSharingMode(oboe::SharingMode::Exclusive)
           .setFormat(oboe::AudioFormat::Float)
           .setChannelCount(2) // Stereo output
           .setSampleRate(sampleRate)
           .setCallback(this);

    if (framesPerCallback > 0) {
        builder.setFramesPerCallback(framesPerCallback);
    }

    // Enable AAudio on API 26+
    builder.setAudioApi(oboe::AudioApi::AAudio);

    oboe::Result result = builder.openStream(mStream);
    if (result != oboe::Result::OK) {
        LOGE("Failed to open stream: %s", oboe::convertToText(result));
        // Fallback to OpenSL ES
        builder.setAudioApi(oboe::AudioApi::OpenSLES);
        result = builder.openStream(mStream);
        if (result != oboe::Result::OK) {
            LOGE("Failed to open stream (OpenSLES): %s", oboe::convertToText(result));
            return false;
        }
    }

    mFramesPerCallback = mStream->getFramesPerCallback();
    mSampleRate = mStream->getSampleRate();

    LOGD("Stream opened: sr=%d, frames=%d, api=%s",
         mSampleRate, mFramesPerCallback,
         oboe::convertToText(mStream->getAudioApi()));

    result = mStream->requestStart();
    if (result != oboe::Result::OK) {
        LOGE("Failed to start stream: %s", oboe::convertToText(result));
        mStream.reset();
        return false;
    }

    LOGD("AudioEngine initialized successfully");
    return true;
}

void AudioEngine::shutdown() {
    if (mStream) {
        mStream->requestStop();
        mStream->close();
        mStream.reset();
    }

    // Clean up recording state
    auto* rec = mRecordingState.exchange(nullptr);
    if (rec) delete rec;

    {
        std::lock_guard<std::mutex> lock(mTracksMutex);
        mTracks.clear();
        mNextTrackId = 0;
    }

    mGlobalPlayhead = 0;
    mIsPlaying = false;
    LOGD("AudioEngine shutdown complete");
}

// ============ Transport ============

void AudioEngine::play() {
    mIsPlaying = true;
    LOGD("Play: playhead=%lld", mGlobalPlayhead.load());
}

void AudioEngine::pause() {
    mIsPlaying = false;
    LOGD("Pause: playhead=%lld", mGlobalPlayhead.load());
}

void AudioEngine::stop() {
    mIsPlaying = false;
    mGlobalPlayhead = 0;

    // Reset all track read heads
    std::lock_guard<std::mutex> lock(mTracksMutex);
    for (auto& track : mTracks) {
        track->readHead = 0;
        track->isPlaying = false;
    }
    LOGD("Stop: playhead reset");
}

void AudioEngine::setPlayhead(int64_t framePosition) {
    mGlobalPlayhead = std::max<int64_t>(0, framePosition);

    std::lock_guard<std::mutex> lock(mTracksMutex);
    for (auto& track : mTracks) {
        track->readHead = std::min(track->readHead, track->bufferFrames);
    }
}

double AudioEngine::getCurrentTimeSeconds() const {
    return static_cast<double>(mGlobalPlayhead.load()) / mSampleRate;
}

// ============ Track Management ============

int32_t AudioEngine::addAudioTrack(const std::string& name) {
    std::lock_guard<std::mutex> lock(mTracksMutex);

    auto track = std::make_unique<AudioTrack>();
    track->id = mNextTrackId++;
    track->name = name;
    track->isMidi = false;
    track->sampleRate = mSampleRate;

    int32_t id = track->id;
    mTracks.push_back(std::move(track));

    LOGD("Added audio track: id=%d, name=%s", id, name.c_str());
    return id;
}

int32_t AudioEngine::addMidiTrack(const std::string& name) {
    std::lock_guard<std::mutex> lock(mTracksMutex);

    auto track = std::make_unique<AudioTrack>();
    track->id = mNextTrackId++;
    track->name = name;
    track->isMidi = true;

    int32_t id = track->id;
    mTracks.push_back(std::move(track));

    LOGD("Added MIDI track: id=%d, name=%s", id, name.c_str());
    return id;
}

void AudioEngine::removeTrack(int32_t trackId) {
    std::lock_guard<std::mutex> lock(mTracksMutex);

    auto it = std::find_if(mTracks.begin(), mTracks.end(),
        [trackId](const std::unique_ptr<AudioTrack>& t) { return t->id == trackId; });

    if (it != mTracks.end()) {
        // Stop recording if this track was recording
        auto* rec = mRecordingState.load();
        if (rec && rec->trackId == trackId) {
            stopRecording(trackId);
        }

        mTracks.erase(it);
        LOGD("Removed track: id=%d", trackId);
    }
}

AudioTrack* AudioEngine::getTrack(int32_t trackId) {
    std::lock_guard<std::mutex> lock(mTracksMutex);
    for (auto& track : mTracks) {
        if (track->id == trackId) return track.get();
    }
    return nullptr;
}

std::vector<int32_t> AudioEngine::getTrackIds() const {
    std::lock_guard<std::mutex> lock(mTracksMutex);
    std::vector<int32_t> ids;
    ids.reserve(mTracks.size());
    for (const auto& track : mTracks) {
        ids.push_back(track->id);
    }
    return ids;
}

// ============ Audio Track Operations ============

bool AudioEngine::loadAudioToTrack(int32_t trackId, const float* data, int64_t frames, int channels, int sampleRate) {
    AudioTrack* track = getTrack(trackId);
    if (!track || track->isMidi) {
        LOGE("Invalid track for audio load: id=%d", trackId);
        return false;
    }

    // Resample se necessário (simple linear - para produção use SoXR/SRC)
    int64_t targetFrames = frames;
    if (sampleRate != mSampleRate) {
        targetFrames = (frames * mSampleRate) / sampleRate;
    }

    std::vector<float> newBuffer;
    newBuffer.resize(targetFrames * 2); // Stereo interleaved

    if (channels == 1) {
        // Mono to stereo
        for (int64_t i = 0; i < frames; ++i) {
            int64_t srcIdx = i;
            int64_t dstIdx = (i * targetFrames) / frames * 2;
            if (dstIdx + 1 < targetFrames * 2) {
                float sample = data[srcIdx];
                newBuffer[dstIdx] = sample;     // Left
                newBuffer[dstIdx + 1] = sample; // Right
            }
        }
    } else if (channels == 2) {
        // Stereo to stereo (copy or resample)
        if (sampleRate == mSampleRate) {
            std::copy(data, data + frames * 2, newBuffer.begin());
        } else {
            // Simple linear resample
            for (int64_t i = 0; i < targetFrames; ++i) {
                double srcPos = (static_cast<double>(i) * frames) / targetFrames;
                int64_t srcIdx = static_cast<int64_t>(srcPos) * 2;
                double frac = srcPos - std::floor(srcPos);

                if (srcIdx + 3 < frames * 2) {
                    for (int ch = 0; ch < 2; ++ch) {
                        float s0 = data[srcIdx + ch];
                        float s1 = data[srcIdx + ch + 2];
                        newBuffer[i * 2 + ch] = s0 + frac * (s1 - s0);
                    }
                }
            }
        }
    }

    // Atomic swap do buffer (thread-safe para audio thread)
    {
        std::lock_guard<std::mutex> lock(mTracksMutex);
        track->buffer = std::move(newBuffer);
        track->bufferFrames = targetFrames;
        track->readHead = 0;
    }

    LOGD("Loaded audio to track %d: %lld frames @ %dHz", trackId, targetFrames, mSampleRate);
    return true;
}

void AudioEngine::startRecording(int32_t trackId, bool overdub) {
    AudioTrack* track = getTrack(trackId);
    if (!track || track->isMidi) {
        LOGE("Cannot record to track: id=%d", trackId);
        return;
    }

    auto* newState = new RecordingState{trackId, overdub, mGlobalPlayhead.load()};
    auto* oldState = mRecordingState.exchange(newState);
    if (oldState) delete oldState;

    // Ensure buffer exists and is large enough
    if (!overdub || track->buffer.empty()) {
        // Allocate 10 minutes max buffer
        int64_t maxFrames = static_cast<int64_t>(mSampleRate * 60 * 10);
        track->buffer.assign(maxFrames * 2, 0.0f);
        track->bufferFrames = maxFrames;
    }
    track->readHead = mGlobalPlayhead.load();

    LOGD("Recording started: track=%d, overdub=%d, playhead=%lld", trackId, overdub, mGlobalPlayhead.load());
}

void AudioEngine::stopRecording(int32_t trackId) {
    auto* state = mRecordingState.exchange(nullptr);
    if (state && state->trackId == trackId) {
        AudioTrack* track = getTrack(trackId);
        if (track) {
            // Trim buffer to recorded length
            int64_t recordedFrames = mGlobalPlayhead.load() - state->startFrame;
            if (recordedFrames > 0 && recordedFrames < track->bufferFrames) {
                track->bufferFrames = recordedFrames;
                track->buffer.resize(recordedFrames * 2);
            }
        }
        delete state;
        LOGD("Recording stopped: track=%d", trackId);
    } else if (state) {
        delete state;
    }
}

// ============ Mixer ============

void AudioEngine::setTrackVolume(int32_t trackId, float volume) {
    AudioTrack* track = getTrack(trackId);
    if (track) {
        track->volume = std::clamp(volume, 0.0f, 1.0f);
    }
}

void AudioEngine::setTrackPan(int32_t trackId, float pan) {
    AudioTrack* track = getTrack(trackId);
    if (track) {
        track->pan = std::clamp(pan, -1.0f, 1.0f);
    }
}

void AudioEngine::setTrackMute(int32_t trackId, bool muted) {
    AudioTrack* track = getTrack(trackId);
    if (track) track->isMuted = muted;
}

void AudioEngine::setTrackSolo(int32_t trackId, bool soloed) {
    AudioTrack* track = getTrack(trackId);
    if (track) track->isSoloed = soloed;
}

void AudioEngine::setTrackArm(int32_t trackId, bool armed) {
    AudioTrack* track = getTrack(trackId);
    if (track) track->isArmed = armed;
}

void AudioEngine::setMasterVolume(float volume) {
    mMasterVolume = std::clamp(volume, 0.0f, 1.0f);
}

// ============ Tempo/Time ============

void AudioEngine::setTempo(double bpm) {
    mTempo = std::clamp(bpm, 20.0, 300.0);
}

void AudioEngine::setTimeSignature(int numerator, int denominator) {
    mTimeSigNum = std::clamp(numerator, 1, 16);
    mTimeSigDen = std::clamp(denominator, 1, 16); // power of 2 typically
}

int64_t AudioEngine::framesToSamples(int64_t frames) const {
    return frames; // Already in frames (samples per channel)
}

// ============ Audio Callback (Oboe) ============

oboe::DataCallbackResult AudioEngine::onAudioReady(
    oboe::AudioStream* audioStream, void* audioData, int32_t numFrames) {

    float* output = static_cast<float*>(audioData);

    // Clear output
    std::fill_n(output, numFrames * 2, 0.0f);

    if (mIsPlaying.load()) {
        renderAudio(output, numFrames);
    }

    // Process recording input (if input stream available)
    // Note: For full duplex, you'd need a separate input stream
    // This is simplified - in production, use oboe::AudioStream for input too

    // External process callback (for visualization, metering)
    if (mProcessCallback) {
        mProcessCallback(output, numFrames);
    }

    return oboe::DataCallbackResult::Continue;
}

void AudioEngine::onErrorBeforeClose(oboe::AudioStream*, oboe::Result error) {
    LOGE("Audio stream error before close: %s", oboe::convertToText(error));
}

void AudioEngine::onErrorAfterClose(oboe::AudioStream*, oboe::Result error) {
    LOGE("Audio stream error after close: %s", oboe::convertToText(error));
    mIsPlaying = false;
}

// ============ Internal Rendering ============

void AudioEngine::renderAudio(float* output, int32_t numFrames) {
    int64_t globalFrame = mGlobalPlayhead.fetch_add(numFrames);
    float masterVol = mMasterVolume.load();

    // Check for any soloed tracks
    bool anySolo = false;
    {
        std::lock_guard<std::mutex> lock(mTracksMutex);
        for (const auto& track : mTracks) {
            if (track->isSoloed) { anySolo = true; break; }
        }
    }

    // Mix all tracks
    std::vector<AudioTrack*> tracksToRender;
    {
        std::lock_guard<std::mutex> lock(mTracksMutex);
        tracksToRender.reserve(mTracks.size());
        for (auto& track : mTracks) {
            tracksToRender.push_back(track.get());
        }
    }

    for (AudioTrack* track : tracksToRender) {
        // Solo logic: if any track is soloed, only play soloed tracks
        if (anySolo && !track->isSoloed) continue;
        if (track->isMuted) continue;

        renderTrack(*track, output, numFrames, globalFrame);
    }

    // Apply master volume
    if (masterVol != 1.0f) {
        applyVolume(output, numFrames, masterVol);
    }
}

void AudioEngine::renderTrack(AudioTrack& track, float* output, int32_t numFrames, int64_t globalFrame) {
    if (track.isMidi) {
        // MIDI rendering would trigger synth here
        // For now, skip - would integrate with a synth engine
        return;
    }

    if (track.buffer.empty() || track.bufferFrames == 0) return;

    int64_t trackFrame = track.readHead;
    int64_t framesAvailable = track.bufferFrames - trackFrame;
    int32_t framesToRender = std::min<int64_t>(numFrames, framesAvailable);

    if (framesToRender <= 0) {
        track.isPlaying = false;
        return;
    }

    track.isPlaying = true;

    // Mix track buffer into output
    const float* trackBuffer = track.buffer.data() + (trackFrame * 2);
    float trackGain = track.volume;

    // Simple mix with pan
    for (int32_t i = 0; i < framesToRender; ++i) {
        float left = trackBuffer[i * 2];
        float right = trackBuffer[i * 2 + 1];

        // Apply pan (constant power)
        float pan = track.pan;
        float leftGain = kPanLaw * std::cos((pan + 1.0f) * M_PI_4);
        float rightGain = kPanLaw * std::sin((pan + 1.0f) * M_PI_4);

        output[i * 2]     += left * leftGain * trackGain;
        output[i * 2 + 1] += right * rightGain * trackGain;
    }

    track.readHead += framesToRender;

    // Loop or stop at end
    if (track.readHead >= track.bufferFrames) {
        track.readHead = 0; // Loop for now
        // track.isPlaying = false; // Or stop
    }
}

void AudioEngine::applyPan(float* buffer, int32_t numFrames, float pan) {
    float leftGain = kPanLaw * std::cos((pan + 1.0f) * M_PI_4);
    float rightGain = kPanLaw * std::sin((pan + 1.0f) * M_PI_4);

    for (int32_t i = 0; i < numFrames; ++i) {
        buffer[i * 2]     *= leftGain;
        buffer[i * 2 + 1] *= rightGain;
    }
}

void AudioEngine::applyVolume(float* buffer, int32_t numFrames, float volume) {
    for (int32_t i = 0; i < numFrames * 2; ++i) {
        buffer[i] *= volume;
    }
}

void AudioEngine::mixBuffers(float* dest, const float* src, int32_t numFrames, float gain) {
    for (int32_t i = 0; i < numFrames * 2; ++i) {
        dest[i] += src[i] * gain;
    }
}

void AudioEngine::processRecording(float* inputBuffer, int32_t numFrames) {
    auto* state = mRecordingState.load();
    if (!state) return;

    AudioTrack* track = getTrack(state->trackId);
    if (!track) return;

    int64_t writePos = mGlobalPlayhead.load() - state->startFrame;
    if (writePos < 0) return;

    int64_t maxWrite = track.bufferFrames - writePos;
    int32_t framesToWrite = std::min<int64_t>(numFrames, maxWrite);
    if (framesToWrite <= 0) return;

    float* trackBuffer = track.buffer.data() + (writePos * 2);

    if (state->overdub) {
        // Mix input with existing
        for (int32_t i = 0; i < framesToWrite; ++i) {
            trackBuffer[i * 2]     += inputBuffer[i * 2];
            trackBuffer[i * 2 + 1] += inputBuffer[i * 2 + 1];
        }
    } else {
        // Replace
        std::copy(inputBuffer, inputBuffer + framesToWrite * 2, trackBuffer);
    }
}

} // namespace musicdaw