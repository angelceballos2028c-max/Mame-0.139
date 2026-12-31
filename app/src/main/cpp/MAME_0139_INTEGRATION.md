# Integración Real de MAME 0.139 en AFBN MAME

## Estado actual de la arquitectura
- **Puente JNI / CMake / SAF FD**: Implementado en `app/src/main/cpp/`.
- **Flujo CI GitHub Actions**: Preparado en `.github/workflows/build-mame-android.yml`.
- **Scripts verificables de descarga, parches y compilación cruzada**: Preparados en `scripts/`.
- **Compilación nativa real en este entorno local de AI Studio**: Desactivada (sin fuente MAME 0.139, sin Android NDK ni CMake instalados).
- **Regla estricta de estado**: La app **SOLO** reporta el núcleo como **FUNCIONAL** cuando se cumplen las 3 condiciones simultáneamente:
  1. `BuildConfig.MAME_CORE_COMPILED == true`
  2. `System.loadLibrary("afbn_mame")` carga sin `UnsatisfiedLinkError`
  3. `MameJNI.nativeIsCoreFunctional()` devuelve `true` (compilado con `AFBN_REAL_MAME_LINKED=1` tras enlazar `prebuilt/<abi>/libemu.a` y los archivos `.a` de drivers/CPU reales de MAME 0.139).

## Fuente oficial verificable de MAME 0.139
- **Release oficial**: `https://github.com/mamedev/mame/releases/tag/mame0139`
- **Archivo fuente oficial**: `https://github.com/mamedev/mame/releases/download/mame0139/mame0139s.zip`
- **Script**: `scripts/fetch_mame0139.sh`
  - Verifica integridad ZIP (`unzip -tq`).
  - Valida marcadores auténticos (`src/emu/emu.h`, `src/emu/mame.c`, `src/emu/audit.c`, `src/emu/fileio.c`, `src/mame/mamedriv.c`, `src/lib/util/chd.c`, `src/lib/util/unzip.c`, `makefile`).
  - Confirma `0.139` en `src/version.c`.
  - Compara SHA-256 si defines `MAME0139_EXPECTED_SHA256` (o guarda el hash real descargado en `.afbn_source_sha256`).

## Archivos nativos preparados
```text
app/src/main/cpp/
├── CMakeLists.txt           # ARM64 (PTR64=1) y ARM32 (PTR64=0), gate AFBN_REAL_MAME_LINKED
├── mame_jni.cpp             # JNI_OnLoad, nativeIsCoreFunctional, nativeRegisterAuxRomFd, A/V, input
├── mame_osd_android.h/.cpp  # Hilo worker, Pause/Resume/Reset/Shutdown, AudioRingBuffer, VideoFrameQueue
├── mame_saf_io.h/.cpp       # Registro POSIX dup(fd) para leer ZIP/CHD vía SAF sin descomprimir
└── MAME_0139_INTEGRATION.md # Esta guía

scripts/
├── fetch_mame0139.sh        # Descarga oficial y verificación SHA-256 / marcadores MAME 0.139
├── patch_mame0139_android.sh# Shim Clang C++14 / ARM64 / Bionic + manifiesto de parches
└── build_mame0139_lib.sh    # Compilación cruzada NDK Clang para arm64-v8a / armeabi-v7a

.github/workflows/
└── build-mame-android.yml   # Flujo GitHub Actions con Android NDK, CMake 3.22.1 y verificación .so
```

## Instrucciones exactas para compilar mediante GitHub Actions
1. **Sincroniza o sube** este proyecto a tu repositorio de GitHub (por ejemplo `main`).
2. *(Recomendado)* Tras la primera descarga, copia el hash SHA-256 del artefacto `afbn-mame-native-logs/.afbn_source_sha256` y guárdalo en GitHub → **Settings → Secrets and variables → Actions → Repository secrets** con el nombre:
   `MAME0139_EXPECTED_SHA256`
3. Ve a la pestaña **Actions** → selecciona **"Build AFBN MAME (Android NDK + MAME 0.139)"**.
4. Pulsa **Run workflow** y elige:
   - `abis`: `arm64-v8a,armeabi-v7a` (ambas arquitecturas ARM64 y ARM32) o una individual.
   - `build_core_archives`: `true`.
5. Al terminar, descarga los 2 artefactos generados:
   - `afbn-mame-debug-apk` → APK compilado con NDK/CMake (`app-debug.apk`).
   - `afbn-mame-native-logs` → logs completos de compilación de MAME 0.139, hash SHA-256 verificado, manifiesto de parches y verificación de símbolos exportados (`llvm-nm -D libafbn_mame.so`).

## Notas técnicas importantes sobre MAME 0.139 (2010) en NDK moderno
- MAME 0.139 se escribió originalmente para GCC 4.x. Si el log `mame0139_<abi>.log` muestra errores de compilación en algún driver o herramienta host (`m68kmake`, `verinfo`), se deben añadir parches puntuales en `scripts/patch_mame0139_android.sh` (manteniendo documentado cada cambio en `.afbn_patches_applied`).
- `scripts/build_mame0139_lib.sh` usa `NDK 26.3.11579264`, `-std=c++14 -fpermissive -Dregister= -DNO_DRC_X86=1`, y genera librerías para:
  - `arm64-v8a` (`PTR64=1`, `armv8-a`)
  - `armeabi-v7a` (`PTR64=0`, `armv7-a`, NEON)
- **Mientras `libemu.a` y los archivos `.a` de drivers no se hayan enlazado con éxito, el flujo seguirá compilando el puente JNI en modo diagnóstico (`AFBN_REAL_MAME_LINKED=0`) y la app NO declarará el núcleo como funcional.**

## Cumplimiento de licencias
- **NO** se incluyen ROMs comerciales ni archivos BIOS protegidos.
- Mantén documentadas todas las modificaciones en `scripts/patch_mame0139_android.sh` para cumplir la licencia histórica de MAME 0.139.
