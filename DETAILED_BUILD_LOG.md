# Yocto Pi5 Build - Detailed Log
# Target: Raspberry Pi 5 | Yocto Scarthgap | WiFi Auto-Connect + SSH Root Login
# Date: Feb 2026
================================================================================

## OBJECTIVE
-----------
Build a minimal Yocto Linux image for Raspberry Pi 5 that:
  - Connects to WiFi (SSID: G1, Password: 12345678) automatically at boot
  - Allows SSH root login via:  ssh root@pi5.local
  - Uses systemd as init manager
  - Resolves pi5.local via mDNS (avahi + libnss-mdns)


================================================================================
## GOLDEN RULE - YOCTO BEST PRACTICE
================================================================================

  NEVER modify cloned upstream layers (poky, meta-openembedded, meta-raspberrypi).

  All customizations MUST go in your own custom layer (meta-mypi in this project).
  Use .bbappend files to override/extend upstream recipes without touching them.

  This keeps your changes:
    - Clean and isolated
    - Easy to version-control
    - Upgrade-safe (you can update upstream layers without losing your changes)


================================================================================
## PART 1 - HOST DEPENDENCIES
================================================================================

Install required packages on your Ubuntu/Debian host machine:

    sudo apt update
    sudo apt install -y \
      gawk wget git diffstat unzip texinfo gcc build-essential \
      chrpath socat cpio python3 python3-pip python3-pexpect \
      xz-utils debianutils iputils-ping python3-git python3-jinja2 \
      libegl1-mesa libsdl1.2-dev pylint xterm python3-subunit \
      mesa-common-dev zstd liblz4-tool file locales libacl1

    sudo locale-gen en_US.UTF-8

  NOTE: Missing any of these will cause cryptic build failures deep into the build.


================================================================================
## PART 2 - REPOSITORY CLONES
================================================================================

Working directory:
    /media/jeevananil/datadrive/test-workspace/yocto-curiosity/test-pi5/

All three repos cloned in parallel targeting the scarthgap branch:

  2.1 Clone Poky (Yocto core + BitBake + OE-core)
  ------------------------------------------------
    git clone -b scarthgap https://git.yoctoproject.org/poky

    Contents:
      poky/meta/            -> OE-core layer (core recipes)
      poky/meta-poky/       -> Poky distro policy layer
      poky/meta-yocto-bsp/  -> Reference BSP layer

  2.2 Clone meta-openembedded
  ---------------------------
    git clone -b scarthgap https://github.com/openembedded/meta-openembedded.git

    Sub-layers used:
      meta-openembedded/meta-oe/         -> Base OE extras (base packages)
      meta-openembedded/meta-python/     -> Python packages
      meta-openembedded/meta-networking/ -> wpa-supplicant, network tools

  2.3 Clone meta-raspberrypi
  --------------------------
    git clone -b scarthgap https://git.yoctoproject.org/meta-raspberrypi

    Provides:
      - MACHINE = "raspberrypi5" definition
      - RPi kernel recipe (linux-raspberrypi)
      - RPi firmware, bootloader, device trees
      - linux-firmware-rpidistro-bcm43455 (WiFi chip firmware)


================================================================================
## PART 3 - CUSTOM LAYER: meta-mypi
================================================================================

  3.1 Create Directory Structure
  ------------------------------
    mkdir -p meta-mypi/conf
    mkdir -p meta-mypi/recipes-connectivity/wifi-config/files
    mkdir -p meta-mypi/recipes-core/images
    mkdir -p meta-mypi/recipes-extended/openssh

  Final structure:
    meta-mypi/
    ├── conf/
    │   └── layer.conf
    ├── recipes-connectivity/
    │   └── wifi-config/
    │       ├── wifi-config.bb
    │       └── files/
    │           └── wpa_supplicant.conf
    ├── recipes-core/
    │   └── images/
    │       └── mypi-image.bb
    └── recipes-extended/
        └── openssh/
            └── openssh_%.bbappend

  3.2 meta-mypi/conf/layer.conf
  ------------------------------
    BBPATH .= ":${LAYERDIR}"
    BBFILES += "${LAYERDIR}/recipes-*/*/*.bb \
                 ${LAYERDIR}/recipes-*/*/*.bbappend"
    BBFILE_COLLECTIONS += "mypi"
    BBFILE_PATTERN_mypi = "^${LAYERDIR}/"
    BBFILE_PRIORITY_mypi = "10"
    LAYERDEPENDS_mypi = "core raspberrypi networking-layer"
    LAYERSERIES_COMPAT_mypi = "scarthgap"

    NOTE: LAYERDEPENDS ensures meta-raspberrypi and meta-networking are loaded first.
    NOTE: BBFILE_PRIORITY_mypi = "10" gives our layer highest priority so our
          bbappend files override upstream recipes correctly.

  3.3 WiFi Config: wpa_supplicant.conf
  -------------------------------------
    Location: meta-mypi/recipes-connectivity/wifi-config/files/wpa_supplicant.conf

    ctrl_interface=/var/run/wpa_supplicant
    ctrl_interface_group=0
    update_config=1

    network={
        ssid="G1"
        psk="12345678"
        key_mgmt=WPA-PSK
    }

    This file is installed to /etc/wpa_supplicant/wpa_supplicant-wlan0.conf on
    the target. The filename suffix "-wlan0" is important - systemd's
    wpa_supplicant@.service template uses it to know which interface to manage.

  3.4 WiFi Recipe: wifi-config.bb
  --------------------------------
    Location: meta-mypi/recipes-connectivity/wifi-config/wifi-config.bb

    Key points:
      - Installs wpa_supplicant.conf to /etc/wpa_supplicant/wpa_supplicant-wlan0.conf
      - Creates systemd symlink:
          /etc/systemd/system/multi-user.target.wants/wpa_supplicant@wlan0.service
          -> /lib/systemd/system/wpa_supplicant@.service
      - This symlink is what enables WiFi auto-connect at every boot
      - RDEPENDS on wpa-supplicant (from meta-networking)
      - File permissions: 0600 (credentials file, not world-readable)

  3.5 SSH Root Login: openssh_%.bbappend
  ----------------------------------------
    Location: meta-mypi/recipes-extended/openssh/openssh_%.bbappend

    The % wildcard means this bbappend applies to ANY version of openssh.
    It patches sshd_config during the install phase using sed:
      - Sets PermitRootLogin yes
      - Sets PasswordAuthentication yes

    IMPORTANT: This is the correct Yocto way - we never touch the upstream
    openssh recipe. We just append our changes via bbappend.

  3.6 Image Recipe: mypi-image.bb
  --------------------------------
    Location: meta-mypi/recipes-core/images/mypi-image.bb

    Inherits from core-image-minimal and adds:
      - kernel-modules              -> All kernel modules
      - linux-firmware-rpidistro-bcm43455  -> WiFi chip firmware (BCM43455)
      - wpa-supplicant              -> WiFi daemon
      - wifi-config                 -> Our custom WiFi config recipe
      - openssh + openssh-sshd      -> SSH server
      - openssh-sftp-server         -> SFTP support
      - avahi-daemon                -> mDNS daemon (for pi5.local)
      - libnss-mdns                 -> mDNS name resolution
      - dhcpcd                      -> DHCP client (gets IP from router)

    IMAGE_FEATURES:
      - allow-empty-password        -> Allows root login without password
      - empty-root-password         -> Sets root password to empty
      - ssh-server-openssh          -> Ensures SSH server is included


================================================================================
## PART 4 - BUILD ENVIRONMENT INITIALIZATION
================================================================================

    source poky/oe-init-build-env build-pi5

  This command:
    - Sources BitBake environment variables
    - Creates build-pi5/ directory
    - Auto-generates build-pi5/conf/local.conf (from template)
    - Auto-generates build-pi5/conf/bblayers.conf (from template)
    - Changes your working directory to build-pi5/

  After this command, all BitBake commands must be run from build-pi5/
  OR you must re-source this script if you open a new terminal.


================================================================================
## PART 5 - bblayers.conf CONFIGURATION
================================================================================

  File: build-pi5/conf/bblayers.conf

  Added all 8 layers in order:

    BBLAYERS ?= " \
      .../poky/meta \
      .../poky/meta-poky \
      .../poky/meta-yocto-bsp \
      .../meta-openembedded/meta-oe \
      .../meta-openembedded/meta-python \
      .../meta-openembedded/meta-networking \
      .../meta-raspberrypi \
      .../meta-mypi \
      "

  LAYER ORDER MATTERS:
    - meta-oe must come before meta-python and meta-networking
    - meta-raspberrypi must come before meta-mypi
    - meta-mypi (our layer) comes last with highest priority


================================================================================
## PART 6 - local.conf CONFIGURATION
================================================================================

  File: build-pi5/conf/local.conf

  Key settings changed/added:

    MACHINE ??= "raspberrypi5"          <- Changed from default qemux86-64

    # systemd init manager
    DISTRO_FEATURES:append = " systemd wifi usrmerge"
    VIRTUAL-RUNTIME_init_manager = "systemd"
    DISTRO_FEATURES_BACKFILL_CONSIDERED:append = " sysvinit"

    # WiFi hardware support in kernel
    MACHINE_FEATURES:append = " wifi"

    # Root login
    EXTRA_IMAGE_FEATURES += "allow-empty-password empty-root-password"
    EXTRA_IMAGE_FEATURES += "ssh-server-openssh"

    # mDNS for pi5.local
    IMAGE_INSTALL:append = " avahi-daemon libnss-mdns"

    # Accept RPi WiFi firmware restricted license
    LICENSE_FLAGS_ACCEPTED += "synaptics-killswitch"

    # Package format
    PACKAGE_CLASSES = "package_ipk"

    # Build parallelism
    BB_NUMBER_THREADS = "8"
    PARALLEL_MAKE = "-j8"


================================================================================
## PART 7 - BUILD ERRORS ENCOUNTERED AND FIXES
================================================================================

  ERROR 1: nss-mdns not found
  ----------------------------
  ERROR: Nothing RPROVIDES 'nss-mdns'

  Root Cause:
    In Yocto scarthgap, the package was renamed from 'nss-mdns' to 'libnss-mdns'.

  Fix:
    In mypi-image.bb:        nss-mdns  ->  libnss-mdns
    In local.conf:           nss-mdns  ->  libnss-mdns

  Lesson: Always verify exact package names using:
    bitbake -s 2>/dev/null | grep <packagename>


  ERROR 2: linux-firmware-rpidistro-bcm43455 skipped (license)
  -------------------------------------------------------------
  ERROR: Has a restricted license 'synaptics-killswitch' which is not listed
         in your LICENSE_FLAGS_ACCEPTED.

  Root Cause:
    RPi's WiFi firmware (BCM43455 chip) has a Synaptics proprietary license.
    Yocto requires explicit opt-in for restricted licenses.

  Fix added to local.conf:
    LICENSE_FLAGS_ACCEPTED += "synaptics-killswitch"

  Lesson: RPi WiFi/BT firmware always requires this license acceptance.


  ERROR 3: dhcpcd depends on udev, udev skipped (missing usrmerge)
  -----------------------------------------------------------------
  ERROR: systemd PROVIDES udev but was skipped:
         missing required distro feature 'usrmerge'

  Root Cause:
    In scarthgap, systemd (which provides udev) requires 'usrmerge' distro
    feature. usrmerge merges /bin, /sbin, /lib into /usr/bin, /usr/sbin,
    /usr/lib - this is the modern Linux filesystem layout.

  Fix added to local.conf:
    DISTRO_FEATURES:append = " systemd wifi usrmerge"

  Lesson: When using systemd in scarthgap, always add 'usrmerge' to
          DISTRO_FEATURES. This is a scarthgap-specific requirement.


================================================================================
## PART 8 - RUNNING THE BUILD
================================================================================

    cd /media/jeevananil/datadrive/test-workspace/yocto-curiosity/test-pi5
    source poky/oe-init-build-env build-pi5
    bitbake mypi-image

  Build Statistics:
    Total tasks:           4686
    Tasks reused (sstate): 2782
    Tasks executed:        1904
    Build result:          ALL SUCCEEDED (1 WARNING)
    Final image size:      ~70 MB compressed (.wic.bz2)

  The build was interrupted once at task ~2750/4686 (59%).
  On resume, BitBake automatically picked up from sstate-cache.
  No work was lost due to sstate caching.


================================================================================
## PART 9 - OUTPUT ARTIFACTS
================================================================================

  Location: build-pi5/tmp/deploy/images/raspberrypi5/

  PRIMARY IMAGE (use this for flashing):
    mypi-image-raspberrypi5.rootfs.wic.bz2       70 MB  <- Flash to SD card
    mypi-image-raspberrypi5.rootfs.wic.bmap       3.8 KB <- bmap for fast flash

  OTHER OUTPUTS:
    mypi-image-raspberrypi5.rootfs.ext3          180 MB  rootfs filesystem
    mypi-image-raspberrypi5.rootfs.tar.bz2        49 MB  rootfs tarball
    Image-raspberrypi5.bin                         27 MB  kernel binary
    bcm2712-rpi-5-b.dtb                            80 KB  device tree
    modules-raspberrypi5.tgz                       19 MB  kernel modules
    mypi-image-raspberrypi5.rootfs.manifest       165 KB  package list


================================================================================
## PART 10 - FLASHING AND BOOTING
================================================================================

  Option A: Using dd (standard)
  ------------------------------
    bunzip2 -k build-pi5/tmp/deploy/images/raspberrypi5/mypi-image-raspberrypi5.rootfs.wic.bz2

    sudo dd if=mypi-image-raspberrypi5.rootfs.wic \
            of=/dev/sdX \
            bs=4M status=progress
    sudo sync

  Option B: Using bmaptool (faster, recommended)
  -----------------------------------------------
    sudo bmaptool copy \
      build-pi5/tmp/deploy/images/raspberrypi5/mypi-image-raspberrypi5.rootfs.wic.bz2 \
      /dev/sdX

    NOTE: Replace /dev/sdX with your actual SD card device.
          Use 'lsblk' to identify the correct device before flashing.
          NEVER flash to your host machine's disk!


================================================================================
## PART 11 - CONNECTING TO THE PI
================================================================================

  After inserting SD card and powering on Pi5:

  1. Pi5 boots and systemd starts wpa_supplicant@wlan0.service
  2. wpa_supplicant reads /etc/wpa_supplicant/wpa_supplicant-wlan0.conf
  3. Connects to WiFi SSID: G1
  4. dhcpcd obtains IP address from router
  5. avahi-daemon advertises pi5.local on the network

  SSH Login:
    ssh root@pi5.local

  No password required (empty root password configured).

  If pi5.local doesn't resolve, find IP from router's DHCP table and use:
    ssh root@<IP_ADDRESS>


================================================================================
## PART 12 - COMPLETE FILE REFERENCE
================================================================================

  meta-mypi/conf/layer.conf
  meta-mypi/recipes-connectivity/wifi-config/wifi-config.bb
  meta-mypi/recipes-connectivity/wifi-config/files/wpa_supplicant.conf
  meta-mypi/recipes-core/images/mypi-image.bb
  meta-mypi/recipes-extended/openssh/openssh_%.bbappend
  build-pi5/conf/bblayers.conf
  build-pi5/conf/local.conf


================================================================================
## PART 13 - USEFUL BITBAKE COMMANDS
================================================================================

  Check available packages:
    bitbake -s 2>/dev/null | grep <name>

  Inspect a recipe's variables:
    bitbake -e <recipe> | grep "^PACKAGES="

  Build a single recipe:
    bitbake <recipe-name>

  Clean a single recipe:
    bitbake -c clean <recipe-name>

  Clean and rebuild a recipe:
    bitbake -c cleansstate <recipe-name> && bitbake <recipe-name>

  List all layers:
    bitbake-layers show-layers

  Show recipe file location:
    bitbake-layers show-recipes <recipe-name>

  Add a new layer:
    bitbake-layers add-layer <path-to-layer>


================================================================================
END OF DETAILED LOG
================================================================================
