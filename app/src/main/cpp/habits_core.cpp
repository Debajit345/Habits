#include <jni.h>
#include <algorithm>
#include <cstdint>
#include <vector>

namespace {

constexpr int kEventActivityResumed = 1;
constexpr int kEventActivityPaused = 2;
constexpr int kEventScreenInteractive = 15;
constexpr int kEventScreenNonInteractive = 16;
constexpr int kEventKeyguardHidden = 18;
constexpr int kEventActivityStopped = 23;
constexpr int kEventDeviceShutdown = 26;

inline void distributeAcrossHours(
    int64_t startMs,
    int64_t endMs,
    const int64_t* hourBounds, // length 25
    int64_t* totalHourly,
    int64_t* appHourly
) {
    if (endMs <= startMs) return;
    for (int h = 0; h < 24; ++h) {
        const int64_t hs = hourBounds[h];
        const int64_t he = hourBounds[h + 1];
        if (he <= startMs) continue;
        if (hs >= endMs) break;
        const int64_t s = std::max(startMs, hs);
        const int64_t e = std::min(endMs, he);
        if (e > s) {
            const int64_t slice = e - s;
            totalHourly[h] += slice;
            appHourly[h] += slice;
        }
    }
}

} // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_habits_app_nativecore_NativeHabitsEngine_nativeAggregateEvents(
    JNIEnv* env,
    jobject /* thiz */,
    jintArray jPkgIndices,
    jintArray jEventTypes,
    jlongArray jTimestamps,
    jintArray jClassHashes,
    jlong windowStartMs,
    jlong windowEndMs,
    jlongArray jHourBounds,
    jint numApps,
    jlongArray jOutTotalAndPickups,
    jlongArray jOutTotalHourly,
    jlongArray jOutAppMs,
    jintArray jOutAppLaunches,
    jlongArray jOutAppHourly
) {
    if (numApps < 0 || numApps > 10000 || windowStartMs > windowEndMs || windowEndMs == windowStartMs) return JNI_FALSE;
    if (!jPkgIndices || !jEventTypes || !jTimestamps || !jClassHashes || !jHourBounds ||
        !jOutTotalAndPickups || !jOutTotalHourly) {
        return JNI_FALSE;
    }
    if (numApps > 0 && (!jOutAppMs || !jOutAppLaunches || !jOutAppHourly)) {
        return JNI_FALSE;
    }

    const jsize count = env->GetArrayLength(jTimestamps);
    if (count < 0) return JNI_FALSE;
    if (env->GetArrayLength(jPkgIndices) < count ||
        env->GetArrayLength(jEventTypes) < count ||
        env->GetArrayLength(jClassHashes) < count ||
        env->GetArrayLength(jHourBounds) < 25 ||
        env->GetArrayLength(jOutTotalAndPickups) < 2 ||
        env->GetArrayLength(jOutTotalHourly) < 24) {
        return JNI_FALSE;
    }
    if (numApps > 0) {
        const int64_t expectedHourlyLen = static_cast<int64_t>(numApps) * 24LL;
        if (env->GetArrayLength(jOutAppMs) < numApps ||
            env->GetArrayLength(jOutAppLaunches) < numApps ||
            static_cast<int64_t>(env->GetArrayLength(jOutAppHourly)) < expectedHourlyLen) {
            return JNI_FALSE;
        }
    }
    if (count == 0) {
        jlong zeroSummary[2] = { 0, 0 };
        std::vector<jlong> zeroHourly(24, 0);
        env->SetLongArrayRegion(jOutTotalAndPickups, 0, 2, zeroSummary);
        env->SetLongArrayRegion(jOutTotalHourly, 0, 24, zeroHourly.data());
        return JNI_TRUE;
    }

    std::vector<jint> pkgIndices(count);
    std::vector<jint> eventTypes(count);
    std::vector<jlong> timestamps(count);
    std::vector<jint> classHashes(count);
    std::vector<jlong> hourBounds(25);

    env->GetIntArrayRegion(jPkgIndices, 0, count, pkgIndices.data());
    env->GetIntArrayRegion(jEventTypes, 0, count, eventTypes.data());
    env->GetLongArrayRegion(jTimestamps, 0, count, timestamps.data());
    env->GetIntArrayRegion(jClassHashes, 0, count, classHashes.data());
    env->GetLongArrayRegion(jHourBounds, 0, 25, hourBounds.data());
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
        return JNI_FALSE;
    }

    std::vector<jlong> totalHourly(24, 0);
    std::vector<jlong> appMs(numApps, 0);
    std::vector<jint> appLaunches(numApps, 0);
    std::vector<jlong> appHourly(static_cast<size_t>(numApps) * 24, 0);

    int32_t activePkg = -1;
    int32_t activeClassHash = 0;
    bool hasActiveClass = false;
    int64_t activeStartMs = 0;
    int64_t pickups = 0;

    auto closeActive = [&](int64_t endMs) {
        if (activePkg < 0 || activePkg >= numApps) {
            activePkg = -1;
            activeClassHash = 0;
            hasActiveClass = false;
            activeStartMs = 0;
            return;
        }
        const int64_t s = std::max(activeStartMs, static_cast<int64_t>(windowStartMs));
        const int64_t e = std::min(endMs, static_cast<int64_t>(windowEndMs));
        if (e > s) {
            const int64_t dur = e - s;
            appMs[activePkg] += dur;
            if (dur >= 1000LL) {
                appLaunches[activePkg] += 1;
            }
            distributeAcrossHours(
                s,
                e,
                hourBounds.data(),
                totalHourly.data(),
                &appHourly[static_cast<size_t>(activePkg) * 24]
            );
        }
        activePkg = -1;
        activeClassHash = 0;
        hasActiveClass = false;
        activeStartMs = 0;
    };

    // Indices assumed sorted or sort index vector if needed.
    std::vector<jsize> order(count);
    for (jsize i = 0; i < count; ++i) order[i] = i;
    bool alreadySorted = true;
    for (jsize i = 1; i < count; ++i) {
        if (timestamps[i] < timestamps[i - 1]) {
            alreadySorted = false;
            break;
        }
    }
    if (!alreadySorted) {
        std::stable_sort(order.begin(), order.end(), [&](jsize a, jsize b) {
            return timestamps[a] < timestamps[b];
        });
    }

    for (jsize idx : order) {
        const int64_t ts = timestamps[idx];
        if (ts > windowEndMs) break;
        const int32_t pkg = pkgIndices[idx];
        const int32_t type = eventTypes[idx];
        const int32_t cls = classHashes[idx];

        switch (type) {
            case kEventActivityResumed:
                if (activePkg >= 0 && activePkg != pkg) {
                    closeActive(ts);
                }
                if (activePkg != pkg) {
                    activePkg = pkg;
                    activeClassHash = cls;
                    hasActiveClass = (cls != 0);
                    activeStartMs = ts;
                } else if (cls != 0) {
                    activeClassHash = cls;
                    hasActiveClass = true;
                }
                break;

            case kEventActivityPaused:
                if (activePkg == pkg) {
                    if (cls == 0 || !hasActiveClass || activeClassHash == cls) {
                        closeActive(ts);
                    }
                }
                break;

            case kEventActivityStopped:
                if (activePkg == pkg) {
                    if (cls == 0 || !hasActiveClass || activeClassHash == cls) {
                        closeActive(ts);
                    }
                }
                break;

            case kEventScreenNonInteractive:
            case kEventDeviceShutdown:
                closeActive(ts);
                break;

            case kEventKeyguardHidden:
                if (ts >= windowStartMs && ts <= windowEndMs) {
                    pickups += 1;
                }
                break;

            case kEventScreenInteractive:
                if (ts >= windowStartMs && ts <= windowEndMs && pickups == 0) {
                    pickups += 1;
                }
                break;

            default:
                break;
        }
    }

    if (activePkg >= 0) {
        closeActive(windowEndMs);
    }

    int64_t totalMs = 0;
    for (int i = 0; i < numApps; ++i) {
        totalMs += appMs[i];
    }

    jlong outSummary[2] = { totalMs, pickups };
    env->SetLongArrayRegion(jOutTotalAndPickups, 0, 2, outSummary);
    env->SetLongArrayRegion(jOutTotalHourly, 0, 24, totalHourly.data());
    if (numApps > 0) {
        env->SetLongArrayRegion(jOutAppMs, 0, numApps, appMs.data());
        env->SetIntArrayRegion(jOutAppLaunches, 0, numApps, appLaunches.data());
        env->SetLongArrayRegion(jOutAppHourly, 0, static_cast<jsize>(static_cast<size_t>(numApps) * 24), appHourly.data());
    }
    return JNI_TRUE;
}

JNIEXPORT jboolean JNICALL
Java_com_habits_app_nativecore_NativeHabitsEngine_nativeIsScheduleActive(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jint startMin,
    jint endMin,
    jint daysMask,
    jint currentMin,
    jint todayBit,
    jint prevBit
) {
    if (startMin <= endMin) {
        return ((daysMask & todayBit) != 0 && currentMin >= startMin && currentMin < endMin)
            ? JNI_TRUE : JNI_FALSE;
    } else {
        const bool active =
            ((daysMask & todayBit) != 0 && currentMin >= startMin) ||
            ((daysMask & prevBit) != 0 && currentMin < endMin);
        return active ? JNI_TRUE : JNI_FALSE;
    }
}

} // extern "C"
