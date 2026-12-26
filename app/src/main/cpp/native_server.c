#include <jni.h>
#include <android/log.h>
#include <dlfcn.h>
#include <pthread.h>
#include <stdatomic.h>
#include <stdbool.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

#define LOG_TAG "XashDS-Native"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

typedef void (*change_game_fn)(const char *);
typedef int (*host_main_fn)(int, char **, const char *, int, change_game_fn);
typedef void (*host_control_fn)(void);

typedef struct server_start_args_s {
    char *working_directory;
    char **argv;
    int argc;
} server_start_args_t;

static pthread_mutex_t g_lock = PTHREAD_MUTEX_INITIALIZER;
static pthread_t g_thread;
static void *g_engine_handle;
static host_main_fn g_host_main;
static host_control_fn g_host_request_quit;
static host_control_fn g_host_reset_quit;
static server_start_args_t g_start_args;
static bool g_started;
static bool g_finished;
static bool g_stopping;
static int g_exit_code;

static char *copy_jstring(JNIEnv *env, jstring value) {
    if (value == NULL) return NULL;
    const char *utf = (*env)->GetStringUTFChars(env, value, NULL);
    if (utf == NULL) return NULL;
    char *copy = strdup(utf);
    (*env)->ReleaseStringUTFChars(env, value, utf);
    return copy;
}

static void free_start_args(server_start_args_t *args) {
    if (args->argv != NULL) {
        for (int i = 0; i < args->argc; ++i) free(args->argv[i]);
        free(args->argv);
    }
    free(args->working_directory);
    memset(args, 0, sizeof(*args));
}

static void *engine_thread_main(void *unused) {
    (void)unused;
    int exit_code;
    if (g_start_args.working_directory != NULL &&
        chdir(g_start_args.working_directory) != 0) {
        LOGE("Cannot change working directory to %s", g_start_args.working_directory);
        exit_code = -1;
    } else {
        LOGI("Starting Xash3D Dedicated Engine");
        exit_code = g_host_main(
            g_start_args.argc,
            g_start_args.argv,
            "xashds",
            0,
            NULL
        );
        LOGI("Xash3D Dedicated Engine exited with code %d", exit_code);
    }

    pthread_mutex_lock(&g_lock);
    g_exit_code = exit_code;
    g_finished = true;
    pthread_mutex_unlock(&g_lock);
    return NULL;
}

JNIEXPORT jboolean JNICALL
Java_com_xashds_gunmod_NativeServer_nativeStart(
    JNIEnv *env, jclass clazz, jstring engine_library,
    jstring working_directory, jstring base_directory, jobjectArray arguments) {
    (void)clazz;
    if (engine_library == NULL || working_directory == NULL ||
        base_directory == NULL || arguments == NULL) {
        LOGE("nativeStart received missing arguments");
        return JNI_FALSE;
    }

    pthread_mutex_lock(&g_lock);
    if (g_started) {
        pthread_mutex_unlock(&g_lock);
        LOGE("A server instance is already active");
        return JNI_FALSE;
    }

    char *library_path = copy_jstring(env, engine_library);
    g_start_args.working_directory = copy_jstring(env, working_directory);
    char *base_directory_path = copy_jstring(env, base_directory);
    if (library_path == NULL || g_start_args.working_directory == NULL ||
        base_directory_path == NULL) {
        free(library_path);
        free(base_directory_path);
        free_start_args(&g_start_args);
        pthread_mutex_unlock(&g_lock);
        return JNI_FALSE;
    }
    if (setenv("XASH3D_BASEDIR", base_directory_path, 1) != 0) {
        LOGE("Cannot set XASH3D_BASEDIR to %s", base_directory_path);
        free(library_path);
        free(base_directory_path);
        free_start_args(&g_start_args);
        pthread_mutex_unlock(&g_lock);
        return JNI_FALSE;
    }
    LOGI("Xash3D writable base directory: %s", base_directory_path);
    free(base_directory_path);

    /*
     * Xash3D's Android_LoadLibrary() deliberately strips directory components
     * from DLL names. It first looks in XASH3D_GAMELIBDIR, then the VFS and
     * finally the linker search path. The DS loads Host_Main directly with
     * dlopen(), so unlike the stock Android launcher it must provide this
     * directory itself before Host_Main loads filesystem_stdio and the game DLL.
     */
    char *library_directory = strdup(library_path);
    if (library_directory == NULL) {
        free(library_path);
        free_start_args(&g_start_args);
        pthread_mutex_unlock(&g_lock);
        return JNI_FALSE;
    }
    char *last_separator = strrchr(library_directory, '/');
    if (last_separator == NULL) {
        LOGE("Engine library path must be absolute: %s", library_path);
        free(library_directory);
        free(library_path);
        free_start_args(&g_start_args);
        pthread_mutex_unlock(&g_lock);
        return JNI_FALSE;
    }
    *last_separator = '\0';
    if (setenv("XASH3D_GAMELIBDIR", library_directory, 1) != 0) {
        LOGE("Cannot set XASH3D_GAMELIBDIR to %s", library_directory);
        free(library_directory);
        free(library_path);
        free_start_args(&g_start_args);
        pthread_mutex_unlock(&g_lock);
        return JNI_FALSE;
    }
    LOGI("Xash3D native library directory: %s", library_directory);
    free(library_directory);

    jsize count = (*env)->GetArrayLength(env, arguments);
    g_start_args.argc = (int)count + 1;
    g_start_args.argv = calloc((size_t)g_start_args.argc + 1, sizeof(char *));
    if (g_start_args.argv == NULL) {
        free(library_path);
        free_start_args(&g_start_args);
        pthread_mutex_unlock(&g_lock);
        return JNI_FALSE;
    }

    g_start_args.argv[0] = strdup("xashds");
    for (jsize i = 0; i < count; ++i) {
        jstring item = (jstring)(*env)->GetObjectArrayElement(env, arguments, i);
        g_start_args.argv[i + 1] = copy_jstring(env, item);
        if (item != NULL) (*env)->DeleteLocalRef(env, item);
        if (g_start_args.argv[i + 1] == NULL) {
            free(library_path);
            free_start_args(&g_start_args);
            pthread_mutex_unlock(&g_lock);
            return JNI_FALSE;
        }
    }

    g_engine_handle = dlopen(library_path, RTLD_NOW | RTLD_GLOBAL);
    if (g_engine_handle == NULL) {
        LOGE("dlopen failed for %s: %s", library_path, dlerror());
        free(library_path);
        free_start_args(&g_start_args);
        pthread_mutex_unlock(&g_lock);
        return JNI_FALSE;
    }
    free(library_path);

    g_host_main = (host_main_fn)dlsym(g_engine_handle, "Host_Main");
    g_host_request_quit = (host_control_fn)dlsym(g_engine_handle, "Host_RequestQuit");
    g_host_reset_quit = (host_control_fn)dlsym(g_engine_handle, "Host_ResetQuit");
    if (g_host_main == NULL || g_host_request_quit == NULL || g_host_reset_quit == NULL) {
        LOGE("Dedicated engine is missing Host_Main / Host_RequestQuit / Host_ResetQuit");
        dlclose(g_engine_handle);
        g_engine_handle = NULL;
        g_host_main = NULL;
        g_host_request_quit = NULL;
        g_host_reset_quit = NULL;
        free_start_args(&g_start_args);
        pthread_mutex_unlock(&g_lock);
        return JNI_FALSE;
    }

    g_host_reset_quit();
    g_finished = false;
    g_stopping = false;
    g_exit_code = 0;
    int result = pthread_create(&g_thread, NULL, engine_thread_main, NULL);
    if (result != 0) {
        LOGE("pthread_create failed: %d", result);
        dlclose(g_engine_handle);
        g_engine_handle = NULL;
        g_host_main = NULL;
        g_host_request_quit = NULL;
        g_host_reset_quit = NULL;
        free_start_args(&g_start_args);
        pthread_mutex_unlock(&g_lock);
        return JNI_FALSE;
    }

    g_started = true;
    pthread_mutex_unlock(&g_lock);
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_xashds_gunmod_NativeServer_nativeStop(JNIEnv *env, jclass clazz) {
    (void)env;
    (void)clazz;
    pthread_mutex_lock(&g_lock);
    if (!g_started || g_stopping) {
        pthread_mutex_unlock(&g_lock);
        return;
    }
    g_stopping = true;
    host_control_fn request_quit = g_host_request_quit;
    pthread_t thread = g_thread;
    pthread_mutex_unlock(&g_lock);

    if (request_quit != NULL) request_quit();
    pthread_join(thread, NULL);

    pthread_mutex_lock(&g_lock);
    g_started = false;
    g_finished = true;
    g_stopping = false;
    if (g_engine_handle != NULL) dlclose(g_engine_handle);
    g_engine_handle = NULL;
    g_host_main = NULL;
    g_host_request_quit = NULL;
    g_host_reset_quit = NULL;
    free_start_args(&g_start_args);
    pthread_mutex_unlock(&g_lock);
}

JNIEXPORT jboolean JNICALL
Java_com_xashds_gunmod_NativeServer_nativeIsRunning(JNIEnv *env, jclass clazz) {
    (void)env;
    (void)clazz;
    pthread_mutex_lock(&g_lock);
    bool running = g_started && !g_finished;
    pthread_mutex_unlock(&g_lock);
    return running ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_com_xashds_gunmod_NativeServer_nativeGetExitCode(JNIEnv *env, jclass clazz) {
    (void)env;
    (void)clazz;
    pthread_mutex_lock(&g_lock);
    int code = g_exit_code;
    pthread_mutex_unlock(&g_lock);
    return (jint)code;
}
