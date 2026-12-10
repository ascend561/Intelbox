/*
 * dce-launcher: tiny native host for the self-contained linux-bionic-arm64 build of DiscordChatExporter.Cli.
 *
 * Why it exists: apps with targetSdk >= 29 cannot execve() files from their own data dir, but they CAN execve files in
 * nativeLibraryDir and dlopen() libraries from the data dir. This launcher ships as libdcelauncher.so (a PIE executable,
 * extracted into nativeLibraryDir), then loads the unpacked .NET runtime from $DCE_ROOT and enters it exactly the way the
 * .NET "apphost" does (hostfxr_main_startupinfo). targetSdk therefore stays at 36.
 */
#include <dlfcn.h>
#include <limits.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

typedef int (*hostfxr_main_startupinfo_fn)(int argc, const char *argv[], const char *host_path,
                                           const char *dotnet_root, const char *app_path);

static void preload(const char *dir, const char *name) {
    char p[PATH_MAX];
    snprintf(p, sizeof p, "%s/%s", dir, name);
    if (access(p, R_OK) == 0 && !dlopen(p, RTLD_NOW | RTLD_GLOBAL))
        fprintf(stderr, "[launcher] preload %s failed: %s\n", name, dlerror());
}

int main(int argc, char **argv) {
    const char *root = getenv("DCE_ROOT");
    if (!root || !*root) { fprintf(stderr, "[launcher] DCE_ROOT not set\n"); return 100; }

    char host[PATH_MAX], app[PATH_MAX], fxr[PATH_MAX];
    snprintf(host, sizeof host, "%s/DiscordChatExporter.Cli", root);
    snprintf(app, sizeof app, "%s/DiscordChatExporter.Cli.dll", root);
    snprintf(fxr, sizeof fxr, "%s/libhostfxr.so", root);
    if (access(app, R_OK) != 0) { fprintf(stderr, "[launcher] missing %s\n", app); return 100; }

    /* TLS: .NET dlopen()s libssl by name; having these already loaded (by SONAME) makes that succeed. */
    preload(root, "libcrypto.so");
    preload(root, "libssl.so");

    void *h = dlopen(fxr, RTLD_NOW | RTLD_GLOBAL);
    if (!h) { fprintf(stderr, "[launcher] dlopen(%s): %s\n", fxr, dlerror()); return 101; }
    hostfxr_main_startupinfo_fn entry = (hostfxr_main_startupinfo_fn)dlsym(h, "hostfxr_main_startupinfo");
    if (!entry) { fprintf(stderr, "[launcher] hostfxr_main_startupinfo not found: %s\n", dlerror()); return 102; }

    const char **nargv = calloc((size_t)argc + 1, sizeof(char *));
    nargv[0] = host;
    for (int i = 1; i < argc; i++) nargv[i] = argv[i];
    return entry(argc, nargv, host, root, app);
}
