#ifndef AFBN_MAME_OSD_ANDROID_H
#define AFBN_MAME_OSD_ANDROID_H

#include <atomic>
#include <condition_variable>
#include <cstddef>
#include <cstdint>
#include <mutex>
#include <string>
#include <thread>
#include <vector>

namespace afbn {

// Real status codes shared verbatim with com.example.core.MameJNI
constexpr int32_t STATUS_OK = 0;
constexpr int32_t ERR_CORE_SOURCE_MISSING = -1001;
constexpr int32_t ERR_NOT_INITIALIZED = -1002;
constexpr int32_t ERR_INVALID_STATE = -1003;
constexpr int32_t ERR_ROM_OPEN_FAILED = -1004;
constexpr int32_t ERR_MISSING_BIOS = -1005;
constexpr int32_t ERR_ROM_INCOMPLETE = -1006;
constexpr int32_t ERR_DRIVER_NOT_FOUND = -1007;
constexpr int32_t ERR_SAVE_STATE_UNSUPPORTED = -1008;
constexpr int32_t ERR_RUNTIME_FAILURE = -1009;
constexpr int32_t ERR_CORE_NOT_LINKED = -1010;

// Real arcade input bitmask matching Kotlin TouchControls & GamepadManager
enum InputBit : uint32_t {
    INPUT_UP      = 1u << 0,
    INPUT_DOWN    = 1u << 1,
    INPUT_LEFT    = 1u << 2,
    INPUT_RIGHT   = 1u << 3,
    INPUT_BTN_A   = 1u << 4,
    INPUT_BTN_B   = 1u << 5,
    INPUT_BTN_C   = 1u << 6,
    INPUT_BTN_D   = 1u << 7,
    INPUT_BTN_E   = 1u << 8,
    INPUT_BTN_F   = 1u << 9,
    INPUT_START   = 1u << 10,
    INPUT_COIN    = 1u << 11,
    INPUT_SELECT  = 1u << 12,
    INPUT_SERVICE = 1u << 13,
    INPUT_TILT    = 1u << 14,
};

struct CoreConfig {
    int32_t sampleRate = 48000;
    int32_t channels = 2;
    int32_t targetFps = 60;
    int32_t performanceMode = 0; // 0=Auto, 1=Performance, 2=Balanced, 3=Quality
    std::string romPath;
    std::string nvramPath;
    std::string statePath;
};

struct VideoFrameInfo {
    int32_t width = 0;
    int32_t height = 0;
    int32_t pitchBytes = 0;
    int32_t rotationDeg = 0;
    bool ready = false;
};

// Thread-safe PCM 16-bit ring buffer feeding Android AudioTrack
class AudioRingBuffer {
public:
    explicit AudioRingBuffer(size_t capacitySamples = 32768);
    void clear();
    size_t write(const int16_t* data, size_t samples);
    size_t read(int16_t* outData, size_t maxSamples);

private:
    std::vector<int16_t> buffer_;
    std::atomic<size_t> head_{0};
    std::atomic<size_t> tail_{0};
};

// Android OSD abstraction bridging authentic MAME 0.139 (src/osd/android) to JNI/Kotlin
class MameOsdAndroid {
public:
    MameOsdAndroid();
    ~MameOsdAndroid();

    MameOsdAndroid(const MameOsdAndroid&) = delete;
    MameOsdAndroid& operator=(const MameOsdAndroid&) = delete;

    // Strictly returns true ONLY when real MAME 0.139 core archives are compiled & linked
    bool isCoreFunctional() const;
    std::string getTargetAbi() const;

    int32_t init(const CoreConfig& config);
    int32_t registerAuxRomFd(const std::string& driverName, int32_t safFd);
    int32_t loadRom(const std::string& driverName, const std::string& zipPath, int32_t safFd);
    int32_t verifyRomSet(const std::string& driverName, const std::string& zipPath, std::string& outReport);
    int32_t runSingleFrame();
    int32_t pause();
    int32_t resume();
    int32_t reset();
    void shutdown();

    void setInputState(int32_t playerIndex, uint32_t bitmask);
    uint32_t getInputState(int32_t playerIndex) const;

    // Called by MAME 0.139 osd_update() when real core runs
    void submitVideoFrame(const uint8_t* srcRgba, int32_t width, int32_t height, int32_t pitchBytes, int32_t rotationDeg);
    bool copyLatestVideoFrame(uint8_t* dstRgba, size_t dstBytes, VideoFrameInfo& outInfo);

    // Called by MAME 0.139 osd_update_audio_stream() when real core runs
    size_t pushAudioSamples(const int16_t* srcPcm, int32_t frames);
    int32_t pullAudioSamples(int16_t* dstPcm, int32_t maxFrames);

    int32_t saveState(int32_t slot, const std::string& targetPath);
    int32_t loadState(int32_t slot, const std::string& sourcePath);

    std::string getLastError() const;
    std::string getCoreVersionString() const;

private:
    void workerLoop();
    void stopWorker();

    bool initialized_ = false;
    std::atomic<bool> running_{false};
    std::atomic<bool> paused_{false};
    std::atomic<bool> stopRequested_{false};

    CoreConfig config_;
    std::atomic<uint32_t> playerInputs_[4];
    std::string lastError_;
    std::string loadedDriver_;

    std::mutex videoMutex_;
    std::vector<uint8_t> videoStaging_;
    VideoFrameInfo videoInfo_;

    AudioRingBuffer audioRing_{48000 * 2}; // 1s stereo safety buffer

    std::mutex lifecycleMutex_;
    std::condition_variable pauseCv_;
    std::thread workerThread_;
};

} // namespace afbn

#endif // AFBN_MAME_OSD_ANDROID_H
