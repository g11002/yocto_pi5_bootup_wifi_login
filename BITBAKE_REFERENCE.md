# BitBake & Yocto Layer Reference Guide
# Covers: Layers, SDK, Folder Structure, BB Files, Variables, Tasks, Classes
================================================================================


================================================================================
## 1. WHAT IS BITBAKE?
================================================================================

BitBake is the BUILD ENGINE of Yocto Project.

Think of it like 'make' but designed to:
  - Cross-compile entire Linux distributions
  - Manage thousands of inter-dependent packages
  - Build for a different architecture (e.g. x86 host -> ARM64 Pi5 target)

It reads:
  - Recipe files (.bb)         -> how to build one package
  - Append files (.bbappend)   -> how to extend a recipe
  - Class files (.bbclass)     -> reusable shared build logic
  - Config files (.conf)       -> global settings (local.conf, bblayers.conf)

BitBake resolves all dependencies and executes tasks in the correct order:
  fetch -> unpack -> patch -> configure -> compile -> install -> package -> image


================================================================================
## 2. WHAT IS A LAYER?
================================================================================

A layer is a DIRECTORY WITH A SPECIFIC STRUCTURE that groups related recipes
and configuration together.

  Layer Directory Structure:
  --------------------------
    meta-mylayer/
    ├── conf/
    │   └── layer.conf            <- registers the layer with BitBake
    ├── recipes-*/
    │   └── <recipe-name>/
    │       ├── <name>.bb         <- recipe file
    │       ├── <name>.bbappend   <- recipe extension file
    │       └── files/            <- local files (configs, patches, scripts)
    ├── classes/
    │   └── *.bbclass             <- reusable class (shared logic)
    └── README


  WHY LAYERS EXIST:
  -----------------
  Layers allow separation of concerns and clean customization:

    Layer                           Role
    ──────────────────────────────────────────────────────────────────
    meta                            OE-core: glibc, gcc, kernel, busybox
    meta-poky                       Poky distro policy (DISTRO = "poky")
    meta-yocto-bsp                  Reference BSPs
    meta-openembedded/meta-oe       Base extras: vim, sudo, screen
    meta-openembedded/meta-python   Python3 packages
    meta-openembedded/meta-networking  wpa-supplicant, iptables, curl
    meta-raspberrypi                Pi5 BSP, kernel, firmware, device trees
    meta-mypi                       YOUR customizations (WiFi, SSH, image)


  LAYER PRIORITY:
  ---------------
  Layers stack on top of each other. Higher priority = overrides lower layers.
  Set in layer.conf:

    BBFILE_PRIORITY_mypi = "10"    <- 10 is high, default upstream layers use 5-6

  This means if both meta-raspberrypi and meta-mypi have a recipe for the same
  package, meta-mypi wins.


  THE GOLDEN RULE:
  ----------------
  NEVER edit cloned upstream layers (poky, meta-openembedded, meta-raspberrypi).
  ALL customizations go in YOUR layer (meta-mypi) using .bbappend files.
  This keeps changes isolated, version-controlled, and upgrade-safe.


================================================================================
## 3. THE SDK (Software Development Kit)
================================================================================

The Yocto SDK is a SELF-CONTAINED TOOLCHAIN generated from your image.
It lets developers compile applications for the target (Pi5 ARM64) on their
host machine (x86 laptop) WITHOUT needing the full Yocto build environment.

  TWO TYPES OF SDK:
  -----------------

  Standard SDK:
    - Cross-compiler (aarch64-poky-linux-gcc)
    - Target sysroot (headers + libraries matching your image)
    - For compiling C/C++ apps targeting Pi5

  Extensible SDK (eSDK):
    - Everything in Standard SDK PLUS
    - Full embedded BitBake environment
    - Can add/modify recipes without the full build
    - Useful for teams working on individual apps


  GENERATE THE SDK:
  -----------------

    # Standard SDK
    bitbake mypi-image -c populate_sdk

    # Extensible SDK
    bitbake mypi-image -c populate_sdk_ext

  Output installer location:
    build-pi5/tmp/deploy/sdk/
      poky-glibc-x86_64-mypi-image-cortexa76-raspberrypi5-toolchain-5.0.sh


  INSTALL AND USE THE SDK:
  ------------------------

    # Step 1: Install the SDK
    ./poky-glibc-x86_64-mypi-image-cortexa76-raspberrypi5-toolchain-5.0.sh

    # Step 2: Activate environment (do this in every new terminal)
    source /opt/poky/5.0/environment-setup-cortexa76-poky-linux

    # Step 3: Compile your app for Pi5
    $CC hello.c -o hello

    # Step 4: Verify it's ARM64 binary
    file hello
    # Output: ELF 64-bit LSB executable, ARM aarch64

  Environment variables set by SDK:
    $CC        -> aarch64-poky-linux-gcc
    $CXX       -> aarch64-poky-linux-g++
    $LD        -> aarch64-poky-linux-ld
    $CFLAGS    -> compile flags tuned for cortexa76
    $LDFLAGS   -> linker flags pointing to target sysroot
    $PKG_CONFIG_PATH -> points to target libraries


================================================================================
## 4. COMPLETE FOLDER STRUCTURE EXPLAINED
================================================================================

  test-pi5/
  │
  ├── poky/
  │   ├── bitbake/                <- BitBake engine source code
  │   ├── meta/                   <- OE-core: glibc, kernel, busybox, gcc, etc.
  │   ├── meta-poky/              <- Poky distro (sets DISTRO="poky")
  │   ├── meta-yocto-bsp/         <- Reference BSPs (beaglebone, edgerouter)
  │   └── oe-init-build-env       <- Script to initialize build environment
  │
  ├── meta-openembedded/
  │   ├── meta-oe/                <- Base extras: screen, vim, sudo, etc.
  │   ├── meta-python/            <- Python3 packages
  │   ├── meta-networking/        <- wpa-supplicant, iptables, curl, etc.
  │   └── meta-filesystems/       <- NTFS, exFAT support
  │
  ├── meta-raspberrypi/
  │   ├── conf/machine/
  │   │   └── raspberrypi5.conf   <- Pi5 machine definition (CPU, features)
  │   ├── recipes-bsp/            <- bootloader, firmware
  │   ├── recipes-kernel/         <- linux-raspberrypi kernel recipe
  │   └── recipes-connectivity/   <- RPi WiFi firmware (bcm43455)
  │
  ├── meta-mypi/                  <- YOUR custom layer
  │   ├── conf/
  │   │   └── layer.conf          <- layer registration
  │   ├── recipes-connectivity/
  │   │   └── wifi-config/
  │   │       ├── wifi-config.bb
  │   │       └── files/
  │   │           └── wpa_supplicant.conf
  │   ├── recipes-core/
  │   │   └── images/
  │   │       └── mypi-image.bb
  │   └── recipes-extended/
  │       └── openssh/
  │           └── openssh_%.bbappend
  │
  └── build-pi5/                  <- Generated build directory
      ├── conf/
      │   ├── local.conf          <- Your machine + distro settings
      │   └── bblayers.conf       <- Which layers are active
      │
      └── tmp/
          ├── deploy/
          │   ├── images/
          │   │   └── raspberrypi5/    <- FINAL OUTPUT IMAGES (.wic, .ext3)
          │   ├── packages/            <- Built .ipk package files
          │   └── sdk/                 <- SDK installer scripts
          │
          ├── work/
          │   └── cortexa76-poky-linux/
          │       └── <recipe-name>/<version>/
          │           ├── git/ or <name>-<ver>/  <- unpacked source (${S})
          │           ├── image/                  <- install staging dir (${D})
          │           ├── packages-split/         <- split package contents
          │           └── temp/                   <- task logs
          │               ├── log.do_fetch
          │               ├── log.do_configure
          │               ├── log.do_compile      <- check here when build fails
          │               └── log.do_install
          │
          ├── sysroots/
          │   ├── x86_64/             <- native tools sysroot (host)
          │   └── raspberrypi5/       <- target sysroot (cross-compile headers)
          │
          └── sstate-cache/           <- Cached task outputs
                                         Makes rebuilds fast (skips done tasks)


================================================================================
## 5. THE .bb RECIPE FILE — COMPLETE GUIDE
================================================================================

A .bb file is a RECIPE. It tells BitBake:
  - Where to get the source code
  - How to configure, compile, and install it
  - What files belong to which packages
  - What other packages it depends on

  NAMING CONVENTION:
  ------------------
    <name>_<version>.bb        e.g. openssh_9.6p1.bb
    <name>_git.bb              e.g. myapp_git.bb  (for git sources)
    <name>.bb                  e.g. myapp.bb      (no version in name)


  COMPLETE RECIPE ANATOMY:
  -------------------------

    # ── METADATA ──────────────────────────────────────────────────────────
    SUMMARY     = "Short one-line description"
    DESCRIPTION = "Longer multi-line description of what this does"
    HOMEPAGE    = "https://project-website.com"
    AUTHOR      = "Your Name <email>"
    SECTION     = "console/network"    # category (optional)

    # ── LICENSE ───────────────────────────────────────────────────────────
    LICENSE = "MIT"
    LIC_FILES_CHKSUM = "file://LICENSE;md5=abc123def456"

    # For well-known licenses use COMMON_LICENSE_DIR:
    LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"

    # ── VERSION ───────────────────────────────────────────────────────────
    PV = "1.0.0"    # Package Version (usually in filename: myapp_1.0.0.bb)
    PR = "r0"       # Package Revision (bump when recipe logic changes, not source)

    # ── SOURCE ────────────────────────────────────────────────────────────
    SRC_URI = "https://example.com/foo-${PV}.tar.gz"
    SRC_URI[md5sum]    = "abc123"
    SRC_URI[sha256sum] = "def456..."

    # ── DEPENDENCIES ──────────────────────────────────────────────────────
    DEPENDS  = "openssl zlib"        # build-time: headers/libs needed to compile
    RDEPENDS:${PN} = "bash libssl"   # runtime: packages needed on the target device

    # ── SOURCE DIRECTORY ──────────────────────────────────────────────────
    S = "${WORKDIR}/foo-${PV}"       # where source is unpacked

    # ── TASKS (build steps) ───────────────────────────────────────────────
    do_configure() {
        ./configure --prefix=/usr --sysconfdir=/etc
    }

    do_compile() {
        oe_runmake    # runs make with proper cross-compile flags
    }

    do_install() {
        install -d ${D}${bindir}
        install -m 0755 foo ${D}${bindir}/foo

        install -d ${D}${sysconfdir}/foo/
        install -m 0644 foo.conf ${D}${sysconfdir}/foo/foo.conf
    }

    # ── PACKAGING ─────────────────────────────────────────────────────────
    FILES:${PN}     = "${bindir}/foo ${sysconfdir}/foo/"
    FILES:${PN}-dev = "${includedir}/*.h ${libdir}/*.a"
    FILES:${PN}-doc = "${docdir}/*"


================================================================================
## 6. VARIABLES — DECLARATION AND USAGE
================================================================================

  ASSIGNMENT OPERATORS:
  ---------------------

    VAR = "value"        # Standard assignment
    VAR := "value"       # Immediate expansion (${} evaluated right now)
    VAR ?= "value"       # Set only if VAR is not already set (weak default)
    VAR ??= "value"      # Even weaker default (lowest priority)


  APPEND / PREPEND:
  -----------------

    VAR = "hello"
    VAR:append  = " world"     # VAR = "hello world"  (space inside quotes!)
    VAR:prepend = "say "       # VAR = "say hello world"
    VAR += "foo"               # append with auto space
    VAR =+ "foo"               # prepend with auto space


  REMOVE:
  -------

    VAR = "a b c d e"
    VAR:remove = "c"           # VAR = "a b d e"


  CONDITIONAL OVERRIDE (by machine/distro/recipe):
  -------------------------------------------------

    # Set differently per machine
    EXTRA_FLAGS:raspberrypi5 = "-DRPI5_SPECIFIC"
    EXTRA_FLAGS:qemux86-64   = "-DQEMU_BUILD"

    # Set differently per distro
    CONF_FILE:poky = "poky.conf"

    # Append only for raspberrypi5
    do_install:append:raspberrypi5() {
        install -m 0755 rpi5-specific-tool ${D}${bindir}/
    }


  COMMON BUILT-IN VARIABLES:
  --------------------------

    Variable              Value / Meaning
    ──────────────────────────────────────────────────────────────────────
    ${PN}                 Package Name          e.g. "wifi-config"
    ${PV}                 Package Version       e.g. "1.0"
    ${PR}                 Package Revision      e.g. "r0"
    ${PF}                 Full name: ${PN}-${PV}-${PR}
    ${WORKDIR}            Recipe workspace      .../tmp/work/.../wifi-config/1.0-r0/
    ${S}                  Source directory      usually ${WORKDIR}/${PN}-${PV}/
    ${B}                  Build directory       defaults to ${S}
    ${D}                  Destination/staging   ${WORKDIR}/image/
    ${T}                  Task logs directory   ${WORKDIR}/temp/
    ${TOPDIR}             build-pi5/ directory
    ${LAYERDIR}           Current layer root
    ${STAGING_DIR_TARGET} Cross-compile sysroot headers/libs
    ${CROSS_COMPILE}      Cross-compiler prefix e.g. aarch64-poky-linux-

    Path variables (map to filesystem paths on TARGET):
    ${sysconfdir}         /etc
    ${bindir}             /usr/bin
    ${sbindir}            /usr/sbin
    ${libdir}             /usr/lib
    ${libexecdir}         /usr/libexec
    ${includedir}         /usr/include
    ${datadir}            /usr/share
    ${docdir}             /usr/share/doc
    ${mandir}             /usr/share/man
    ${localstatedir}      /var
    ${systemd_system_unitdir}   /lib/systemd/system
    ${sysconfdir}/systemd/system/multi-user.target.wants/


================================================================================
## 7. TASKS — THE BUILD PIPELINE
================================================================================

  Every recipe runs through these tasks in order:

    Task                         What it does
    ──────────────────────────────────────────────────────────────────────────
    do_fetch                     Download source (wget, git clone, etc.)
    do_unpack                    Extract tarball or checkout git repo
    do_patch                     Apply .patch files listed in SRC_URI
    do_prepare_recipe_sysroot    Set up cross-compile headers/libs
    do_configure                 Run ./configure or cmake or meson setup
    do_compile                   Run make / ninja / custom build command
    do_install                   Copy built files into ${D} staging area
    do_package                   Split ${D} into sub-packages
    do_package_write_ipk         Create .ipk package files
    do_populate_sysroot          Export headers/libs for other recipes to use
    do_rootfs                    Assemble rootfs from all packages
    do_image                     Create final image (.wic, .ext3, .tar.bz2)
    do_image_complete            Final post-processing


  WRITING TASKS:
  --------------

    # Define a completely new task
    do_mycheck() {
        echo "Source is at: ${S}"
        ls ${S}
    }
    addtask do_mycheck after do_unpack before do_configure


    # Append to an existing task (most common pattern)
    do_install:append() {
        install -m 0755 ${WORKDIR}/myscript.sh ${D}${bindir}/myscript.sh
    }

    # Prepend to an existing task
    do_configure:prepend() {
        export CUSTOM_FLAG="enabled"
    }

    # Append only for a specific machine
    do_install:append:raspberrypi5() {
        install -m 0644 ${WORKDIR}/rpi5.conf ${D}${sysconfdir}/rpi5.conf
    }


  USEFUL FUNCTIONS INSIDE TASKS:
  --------------------------------

    oe_runmake                   # runs make with proper cross flags
    oe_runmake install           # runs make install into ${D}
    install -d <dir>             # create directory
    install -m 0755 <src> <dst>  # install executable
    install -m 0644 <src> <dst>  # install regular file
    install -m 0600 <src> <dst>  # install sensitive file (e.g. credentials)

    # Shell functions work normally inside tasks:
    if [ -f "${S}/optional.c" ]; then
        oe_runmake optional
    fi

    for f in ${WORKDIR}/configs/*.conf; do
        install -m 0644 $f ${D}${sysconfdir}/
    done


================================================================================
## 8. SRC_URI — FETCHING SOURCE CODE
================================================================================

    # HTTP/HTTPS tarball
    SRC_URI = "https://example.com/foo-${PV}.tar.gz"
    SRC_URI[sha256sum] = "abc123..."

    # Git repository (always pin to a commit hash)
    SRC_URI = "git://github.com/user/repo.git;protocol=https;branch=main"
    SRCREV  = "a1b2c3d4e5f6..."
    S       = "${WORKDIR}/git"

    # Local file (from files/ directory next to the .bb file)
    SRC_URI = "file://wpa_supplicant.conf"
    SRC_URI = "file://myscript.sh"

    # Apply a patch
    SRC_URI = "https://example.com/foo-${PV}.tar.gz \
               file://fix-compilation.patch"

    # Multiple sources
    SRC_URI = "https://example.com/foo-${PV}.tar.gz \
               file://myconfig.conf \
               file://fix-bug.patch \
               file://init-script.sh"

    # Git submodule
    SRC_URI = "git://github.com/user/repo.git;protocol=https;branch=main \
               gitsm://github.com/user/submod.git;protocol=https;destsuffix=git/submod"


================================================================================
## 9. inherit — REUSING LOGIC WITH CLASSES
================================================================================

  'inherit' pulls in a .bbclass file which provides pre-built task logic.
  You write only what is different from the standard behaviour.

    Class                  What it provides
    ──────────────────────────────────────────────────────────────────────
    autotools              do_configure (./configure), do_compile (make)
    cmake                  CMake-based configure and compile
    meson                  Meson-based configure and compile
    systemd                systemd service installation helpers
    python3native          Python3 available at build time
    allarch                Marks recipe as arch-independent (no cross-compile)
    pkgconfig              pkg-config support
    useradd                Create system users on target device
    update-rc.d            SysV init script handling
    gettext                Internationalization support


  EXAMPLE — autotools recipe:
  ----------------------------

    inherit autotools

    # autotools provides do_configure, do_compile, do_install automatically
    # Only override what's different:
    EXTRA_OECONF = "--disable-tests --enable-wifi"

    # Append extra install steps
    do_install:append() {
        install -m 0644 ${S}/extra.conf ${D}${sysconfdir}/
    }


  EXAMPLE — systemd service recipe:
  -----------------------------------

    inherit systemd

    SYSTEMD_SERVICE:${PN} = "myapp.service"
    SYSTEMD_AUTO_ENABLE   = "enable"

    SRC_URI += "file://myapp.service"

    do_install:append() {
        install -d ${D}${systemd_system_unitdir}
        install -m 0644 ${WORKDIR}/myapp.service \
            ${D}${systemd_system_unitdir}/myapp.service
    }


================================================================================
## 10. .bbappend — EXTENDING RECIPES WITHOUT MODIFYING THEM
================================================================================

  This is the CORE YOCTO PATTERN for customization.

  Instead of editing an upstream recipe, you create a .bbappend in your layer:

    meta-mypi/
      recipes-extended/
        openssh/
          openssh_%.bbappend      <- % wildcard matches any openssh version


  WHAT YOU CAN DO IN A .bbappend:
  --------------------------------

    # 1. Append to task (most common)
    do_install:append() {
        sed -i 's/^#PermitRootLogin.*/PermitRootLogin yes/' \
            ${D}${sysconfdir}/ssh/sshd_config
    }

    # 2. Add files to SRC_URI
    SRC_URI:append = " file://my-banner file://my-patch.patch"
    FILESEXTRAPATHS:prepend := "${THISDIR}/files:"

    # 3. Change configure flags
    EXTRA_OECONF:append = " --with-myfeature"

    # 4. Add runtime dependencies
    RDEPENDS:${PN}:append = " my-extra-package"

    # 5. Override a variable completely
    MY_SETTING:pn-openssh = "new_value"

  NOTE: FILESEXTRAPATHS:prepend := "${THISDIR}/files:"
  This tells BitBake to look for files in your .bbappend's files/ directory
  BEFORE looking in the original recipe's directory. Always add this when
  adding new files via SRC_URI in a .bbappend.


================================================================================
## 11. PACKAGING — SPLITTING ONE RECIPE INTO MULTIPLE PACKAGES
================================================================================

    # Define which sub-packages exist
    PACKAGES = "${PN} ${PN}-dev ${PN}-doc ${PN}-utils ${PN}-dbg"

    # Assign files to each sub-package
    FILES:${PN}       = "${bindir}/foo ${sysconfdir}/foo.conf"
    FILES:${PN}-dev   = "${includedir}/*.h ${libdir}/libfoo.a ${libdir}/pkgconfig/*"
    FILES:${PN}-doc   = "${docdir}/* ${mandir}/*"
    FILES:${PN}-utils = "${bindir}/foo-tool ${bindir}/foo-helper"

    # Per sub-package runtime dependencies
    RDEPENDS:${PN}       = "libc"
    RDEPENDS:${PN}-utils = "${PN} python3"

    # In image recipe, install only specific sub-packages:
    IMAGE_INSTALL:append = " foo foo-utils"   # NOT foo-dev or foo-doc


================================================================================
## 12. COMPLETE REAL-WORLD RECIPE EXAMPLES
================================================================================

  EXAMPLE A — Simple config-only recipe (no compilation):
  --------------------------------------------------------

    # meta-mypi/recipes-connectivity/wifi-config/wifi-config.bb

    SUMMARY = "WiFi configuration for Pi5 - connects to G1 on boot"
    LICENSE = "MIT"
    LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"

    SRC_URI = "file://wpa_supplicant.conf"
    S = "${WORKDIR}"

    inherit allarch                    # no compilation, arch-independent

    RDEPENDS:${PN} = "wpa-supplicant"  # runtime: wpa_supplicant binary needed

    do_install() {
        install -d ${D}${sysconfdir}/wpa_supplicant/
        install -m 0600 ${WORKDIR}/wpa_supplicant.conf \
            ${D}${sysconfdir}/wpa_supplicant/wpa_supplicant-wlan0.conf

        install -d ${D}${sysconfdir}/systemd/system/multi-user.target.wants/
        ln -sf /lib/systemd/system/wpa_supplicant@.service \
            ${D}${sysconfdir}/systemd/system/multi-user.target.wants/wpa_supplicant@wlan0.service
    }

    FILES:${PN} += " \
        ${sysconfdir}/wpa_supplicant/ \
        ${sysconfdir}/systemd/system/multi-user.target.wants/ \
    "


  EXAMPLE B — C application with systemd service:
  -------------------------------------------------

    # meta-mypi/recipes-myapp/myapp/myapp_1.0.bb

    SUMMARY = "My custom Pi5 daemon"
    LICENSE = "MIT"
    LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"

    SRC_URI = "file://myapp.c \
               file://myapp.service"
    S = "${WORKDIR}"

    DEPENDS        = "openssl"             # needs openssl headers to compile
    RDEPENDS:${PN} = "openssl"             # needs openssl libs at runtime

    inherit systemd
    SYSTEMD_SERVICE:${PN} = "myapp.service"
    SYSTEMD_AUTO_ENABLE   = "enable"

    do_compile() {
        ${CC} ${CFLAGS} ${LDFLAGS} myapp.c -o myapp -lssl -lcrypto
    }

    do_install() {
        install -d ${D}${bindir}
        install -m 0755 ${B}/myapp ${D}${bindir}/myapp

        install -d ${D}${systemd_system_unitdir}
        install -m 0644 ${WORKDIR}/myapp.service \
            ${D}${systemd_system_unitdir}/myapp.service
    }

    FILES:${PN} = "${bindir}/myapp \
                   ${systemd_system_unitdir}/myapp.service"


  EXAMPLE C — Python script recipe:
  -----------------------------------

    # meta-mypi/recipes-myapp/myscript/myscript_1.0.bb

    SUMMARY = "My Python monitoring script"
    LICENSE = "MIT"
    LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"

    SRC_URI = "file://monitor.py"
    S = "${WORKDIR}"

    inherit allarch

    RDEPENDS:${PN} = "python3 python3-requests"

    do_install() {
        install -d ${D}${bindir}
        install -m 0755 ${WORKDIR}/monitor.py ${D}${bindir}/monitor
    }

    FILES:${PN} = "${bindir}/monitor"


  EXAMPLE D — Git-sourced application:
  --------------------------------------

    # meta-mypi/recipes-myapp/myapp/myapp_git.bb

    SUMMARY = "My app fetched from git"
    LICENSE = "MIT"
    LIC_FILES_CHKSUM = "file://LICENSE;md5=abc123"

    SRC_URI  = "git://github.com/myuser/myapp.git;protocol=https;branch=main"
    SRCREV   = "a1b2c3d4e5f67890abcdef1234567890abcdef12"
    S        = "${WORKDIR}/git"
    PV       = "1.0+git${SRCPV}"

    inherit autotools                  # assumes project has ./configure

    DEPENDS = "libusb1"
    RDEPENDS:${PN} = "libusb1"

    EXTRA_OECONF = "--enable-pi5 --disable-debug"

    do_install:append() {
        install -m 0644 ${S}/README ${D}${docdir}/myapp/README
    }


================================================================================
## 13. IMAGE RECIPE — HOW TO BUILD A CUSTOM IMAGE
================================================================================

    # meta-mypi/recipes-core/images/mypi-image.bb

    # Start from a base image
    require recipes-core/images/core-image-minimal.bb

    SUMMARY = "Custom Pi5 image"

    # Add packages
    IMAGE_INSTALL:append = " \
        my-package-1 \
        my-package-2 \
        openssh \
        wpa-supplicant \
    "

    # Image features
    EXTRA_IMAGE_FEATURES += " \
        allow-empty-password \
        empty-root-password \
        ssh-server-openssh \
        debug-tweaks \
    "

    # Available base images to require from:
    #   core-image-minimal       <- smallest, no package manager
    #   core-image-minimal-dev   <- minimal + dev tools
    #   core-image-full-cmdline  <- full command line tools
    #   core-image-sato          <- full GUI (GNOME-based)


================================================================================
## 14. USEFUL BITBAKE COMMANDS
================================================================================

    # Build an image or recipe
    bitbake mypi-image
    bitbake openssh

    # List all available recipes and versions
    bitbake -s 2>/dev/null | grep <name>

    # Show all variables for a recipe (very useful for debugging)
    bitbake -e openssh | grep "^PACKAGES="
    bitbake -e openssh | grep "^SRC_URI"

    # Run a specific task only
    bitbake openssh -c compile
    bitbake openssh -c install

    # Clean a recipe (keeps sstate)
    bitbake openssh -c clean

    # Full clean including sstate (forces complete rebuild)
    bitbake openssh -c cleansstate

    # Rebuild everything from scratch
    bitbake mypi-image -c cleanall && bitbake mypi-image

    # List all layers currently active
    bitbake-layers show-layers

    # Show where a recipe comes from
    bitbake-layers show-recipes openssh

    # Add a layer
    bitbake-layers add-layer /path/to/meta-mylayer

    # Create a new layer scaffold
    bitbake-layers create-layer meta-newlayer

    # Find which recipe provides a package
    bitbake-layers show-recipes | grep wpa

    # Show task dependency graph
    bitbake -g mypi-image && cat task-depends.dot


================================================================================
## 15. DEBUGGING FAILED BUILDS
================================================================================

  When a build fails, BitBake tells you which task failed.
  Go to the recipe's temp/ directory to read the log:

    build-pi5/tmp/work/cortexa76-poky-linux/<recipe>/<version>/temp/
      log.do_configure      <- config failures
      log.do_compile        <- compiler errors
      log.do_install        <- install errors
      run.do_compile        <- the actual script that was run


  Common debug steps:

    # 1. Read the error log
    cat build-pi5/tmp/work/cortexa76-poky-linux/openssh/9.6p1-r0/temp/log.do_compile

    # 2. Drop into devshell (interactive shell in recipe environment)
    bitbake openssh -c devshell
    # Now you're in ${S} with all cross-compile vars set. You can run
    # ./configure manually, inspect the source, etc.

    # 3. Check variable values
    bitbake -e openssh 2>/dev/null | grep "^MY_VAR"

    # 4. Force re-run of a task (even if sstate says it's done)
    bitbake openssh -c compile -f


================================================================================
## 16. CONCEPT SUMMARY TABLE
================================================================================

    Concept              What it is
    ──────────────────────────────────────────────────────────────────────────
    Layer                Directory grouping recipes. Stacked by priority.
    Recipe (.bb)         Instructions to fetch/build/install one package.
    bbappend             Extends a recipe from your layer. Never edit upstream.
    Class (.bbclass)     Reusable task logic. Pulled in via 'inherit'.
    DEPENDS              Build-time dep (compiler needs headers/libs to build).
    RDEPENDS             Runtime dep (target device needs the package to run).
    SRC_URI              Where to get source (http, git, file://).
    ${D}                 Staging area. Install here, not directly to /usr/bin.
    ${WORKDIR}           Recipe's private workspace during the entire build.
    ${S}                 Where the source code lives inside WORKDIR.
    sstate-cache         Cached task outputs. Makes rebuilds very fast.
    SDK                  Extracted cross-toolchain for application developers.
    MACHINE              Target hardware definition (e.g. raspberrypi5).
    DISTRO               Distribution policy (e.g. poky).
    IMAGE_INSTALL        List of packages to include in the final image.
    EXTRA_IMAGE_FEATURES High-level image capabilities (ssh, debug, etc.).
    DISTRO_FEATURES      Distro-wide feature flags (systemd, wifi, x11, etc.).
    MACHINE_FEATURES     Hardware capability flags (wifi, bluetooth, screen).
    LICENSE_FLAGS_ACCEPTED  Explicit opt-in for restricted/proprietary licenses.


================================================================================
END OF BITBAKE REFERENCE
================================================================================
