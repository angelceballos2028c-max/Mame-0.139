#include "mame_saf_io.h"

#include <mutex>
#include <string>
#include <unordered_map>
#include <unistd.h>

namespace {
std::mutex gSafMutex;
std::unordered_map<std::string, int> gSafFds;

std::string normalizeKey(const char* raw) {
    if (!raw) return {};
    std::string key(raw);
    const std::string prefix = "saf://";
    if (key.rfind(prefix, 0) == 0) {
        key = key.substr(prefix.size());
    }
    // Strip optional .zip / .chd suffix so MAME driver lookup matches reliably
    const auto dotPos = key.rfind('.');
    if (dotPos != std::string::npos) {
        key = key.substr(0, dotPos);
    }
    return key;
}
} // namespace

extern "C" {

int afbn_saf_register_fd(const char* rom_key, int saf_fd) {
    if (!rom_key || saf_fd < 0) return -1;
    std::lock_guard<std::mutex> lock(gSafMutex);
    const std::string key = normalizeKey(rom_key);
    auto it = gSafFds.find(key);
    if (it != gSafFds.end() && it->second >= 0) {
        close(it->second);
    }
    gSafFds[key] = saf_fd;
    return 0;
}

int afbn_saf_dup_fd(const char* rom_key) {
    if (!rom_key) return -1;
    std::lock_guard<std::mutex> lock(gSafMutex);
    const std::string key = normalizeKey(rom_key);
    auto it = gSafFds.find(key);
    if (it == gSafFds.end() || it->second < 0) return -1;
    int duplicated = dup(it->second);
    if (duplicated >= 0) {
        lseek(duplicated, 0, SEEK_SET);
    }
    return duplicated;
}

int afbn_saf_has_fd(const char* rom_key) {
    if (!rom_key) return 0;
    std::lock_guard<std::mutex> lock(gSafMutex);
    const std::string key = normalizeKey(rom_key);
    auto it = gSafFds.find(key);
    return (it != gSafFds.end() && it->second >= 0) ? 1 : 0;
}

void afbn_saf_unregister_fd(const char* rom_key) {
    if (!rom_key) return;
    std::lock_guard<std::mutex> lock(gSafMutex);
    const std::string key = normalizeKey(rom_key);
    auto it = gSafFds.find(key);
    if (it != gSafFds.end()) {
        if (it->second >= 0) close(it->second);
        gSafFds.erase(it);
    }
}

void afbn_saf_clear_all(void) {
    std::lock_guard<std::mutex> lock(gSafMutex);
    for (auto& kv : gSafFds) {
        if (kv.second >= 0) close(kv.second);
    }
    gSafFds.clear();
}

} // extern "C"
