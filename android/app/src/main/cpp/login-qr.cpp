#include <jni.h>
#include <vector>
#include "qrcodegen.hpp"

// Use the desktop QR encoder here as well. Never send the challenge to an image service.
extern "C" JNIEXPORT jintArray JNICALL
Java_io_github_queqian1961_relaxer_ScanLogin_encode(JNIEnv *env, jclass, jstring link) {
    const char *text = env->GetStringUTFChars(link, nullptr);
    if (!text) return nullptr;
    try {
        auto qr = qrcodegen::QrCode::encodeText(text, qrcodegen::QrCode::Ecc::MEDIUM);
        env->ReleaseStringUTFChars(link, text);
        text = nullptr;
        const int size = qr.getSize() + 8;
        std::vector<jint> pixels(size * size, -1);
        for (int y = 0; y < qr.getSize(); ++y)
            for (int x = 0; x < qr.getSize(); ++x)
                if (qr.getModule(x, y)) pixels[(y + 4) * size + x + 4] = -16777216;
        auto result = env->NewIntArray(size * size);
        if (result) env->SetIntArrayRegion(result, 0, size * size, pixels.data());
        return result;
    } catch (...) {
        if (text) env->ReleaseStringUTFChars(link, text);
        return nullptr;
    }
}
