# Yocto Pi5 - Quick Reference Guide
# Raspberry Pi 5 | Scarthgap | WiFi Auto-Connect | SSH Root Login
================================================================================


## WHAT THIS BUILD PRODUCES
----------------------------
  - Minimal Linux image for Raspberry Pi 5
  - Auto-connects to WiFi on boot  (SSID: G1 | Password: 12345678)
  - SSH root login:  ssh root@pi5.local  (no password)
  - Init manager: systemd


================================================================================
## STEP 1 — INSTALL HOST DEPENDENCIES
================================================================================

    sudo apt update && sudo apt install -y \
      gawk wget git diffstat unzip texinfo gcc build-essential chrpath socat \
      cpio python3 python3-pip python3-pexpect xz-utils debianutils \
      iputils-ping python3-git python3-jinja2 libegl1-mesa libsdl1.2-dev \
      pylint xterm python3-subunit mesa-common-dev zstd liblz4-tool \
      file locales libacl1 && sudo locale-gen en_US.UTF-8


================================================================================
## STEP 2 — CLONE ALL LAYERS
================================================================================

    cd /media/jeevananil/datadrive/test-workspace/yocto-curiosity/test-pi5

    git clone -b scarthgap https://git.yoctoproject.org/poky
    git clone -b scarthgap https://github.com/openembedded/meta-openembedded.git
    git clone -b scarthgap https://git.yoctoproject.org/meta-raspberrypi

  Layers used:
    poky/meta                          -> OE core
    poky/meta-poky                     -> Poky distro
    poky/meta-yocto-bsp                -> Reference BSPs
    meta-openembedded/meta-oe          -> OE extras
    meta-openembedded/meta-python      -> Python packages
    meta-openembedded/meta-networking  -> wpa-supplicant, network tools
    meta-raspberrypi                   -> Pi5 BSP + firmware
    meta-mypi                          -> YOUR custom layer (WiFi + SSH config)


================================================================================
## STEP 3 — CREATE CUSTOM LAYER: meta-mypi
================================================================================

    mkdir -p meta-mypi/conf
    mkdir -p meta-mypi/recipes-connectivity/wifi-config/files
    mkdir -p meta-mypi/recipes-core/images
    mkdir -p meta-mypi/recipes-extended/openssh


  FILE: meta-mypi/conf/layer.conf
  --------------------------------
    BBPATH .= ":${LAYERDIR}"
    BBFILES += "${LAYERDIR}/recipes-*/*/*.bb \
                 ${LAYERDIR}/recipes-*/*/*.bbappend"
    BBFILE_COLLECTIONS += "mypi"
    BBFILE_PATTERN_mypi = "^${LAYERDIR}/"
    BBFILE_PRIORITY_mypi = "10"
    LAYERDEPENDS_mypi = "core raspberrypi networking-layer"
    LAYERSERIES_COMPAT_mypi = "scarthgap"


  FILE: meta-mypi/recipes-connectivity/wifi-config/files/wpa_supplicant.conf
  ---------------------------------------------------------------------------
    ctrl_interface=/var/run/wpa_supplicant
    ctrl_interface_group=0
    update_config=1

    network={
        ssid="G1"
        psk="12345678"
        key_mgmt=WPA-PSK
    }


  FILE: meta-mypi/recipes-connectivity/wifi-config/wifi-config.bb
  ----------------------------------------------------------------
    SUMMARY = "WiFi configuration for Pi5"
    LICENSE = "MIT"
    LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"
    SRC_URI = "file://wpa_supplicant.conf"
    S = "${WORKDIR}"
    inherit allarch
    RDEPENDS:${PN} = "wpa-supplicant"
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


  FILE: meta-mypi/recipes-extended/openssh/openssh_%.bbappend
  -------------------------------------------------------------
    do_install:append() {
        sed -i 's/^#*PermitRootLogin.*/PermitRootLogin yes/' \
            ${D}${sysconfdir}/ssh/sshd_config
        sed -i 's/^#*PasswordAuthentication.*/PasswordAuthentication yes/' \
            ${D}${sysconfdir}/ssh/sshd_config
    }


  FILE: meta-mypi/recipes-core/images/mypi-image.bb
  ---------------------------------------------------
    require recipes-core/images/core-image-minimal.bb
    SUMMARY = "Minimal Pi5 image with WiFi and SSH"
    IMAGE_INSTALL:append = " \
        kernel-modules \
        linux-firmware-rpidistro-bcm43455 \
        wpa-supplicant \
        wifi-config \
        openssh \
        openssh-sshd \
        openssh-sftp-server \
        avahi-daemon \
        libnss-mdns \
        dhcpcd \
    "
    EXTRA_IMAGE_FEATURES += "allow-empty-password empty-root-password ssh-server-openssh"


================================================================================
## STEP 4 — INITIALIZE BUILD ENVIRONMENT
================================================================================

    source poky/oe-init-build-env build-pi5

  Creates build-pi5/ and generates default conf files.
  NOTE: Run this every time you open a new terminal before using bitbake.


================================================================================
## STEP 5 — CONFIGURE bblayers.conf
================================================================================

  File: build-pi5/conf/bblayers.conf

    BBLAYERS ?= " \
      /media/jeevananil/datadrive/test-workspace/yocto-curiosity/test-pi5/poky/meta \
      /media/jeevananil/datadrive/test-workspace/yocto-curiosity/test-pi5/poky/meta-poky \
      /media/jeevananil/datadrive/test-workspace/yocto-curiosity/test-pi5/poky/meta-yocto-bsp \
      /media/jeevananil/datadrive/test-workspace/yocto-curiosity/test-pi5/meta-openembedded/meta-oe \
      /media/jeevananil/datadrive/test-workspace/yocto-curiosity/test-pi5/meta-openembedded/meta-python \
      /media/jeevananil/datadrive/test-workspace/yocto-curiosity/test-pi5/meta-openembedded/meta-networking \
      /media/jeevananil/datadrive/test-workspace/yocto-curiosity/test-pi5/meta-raspberrypi \
      /media/jeevananil/datadrive/test-workspace/yocto-curiosity/test-pi5/meta-mypi \
      "


================================================================================
## STEP 6 — CONFIGURE local.conf
================================================================================

  File: build-pi5/conf/local.conf  — Key settings to add/change:

    MACHINE ??= "raspberrypi5"

    DISTRO_FEATURES:append = " systemd wifi usrmerge"
    VIRTUAL-RUNTIME_init_manager = "systemd"
    DISTRO_FEATURES_BACKFILL_CONSIDERED:append = " sysvinit"

    MACHINE_FEATURES:append = " wifi"

    EXTRA_IMAGE_FEATURES += "allow-empty-password empty-root-password"
    EXTRA_IMAGE_FEATURES += "ssh-server-openssh"

    IMAGE_INSTALL:append = " avahi-daemon libnss-mdns"

    LICENSE_FLAGS_ACCEPTED += "synaptics-killswitch"

    PACKAGE_CLASSES = "package_ipk"
    BB_NUMBER_THREADS = "8"
    PARALLEL_MAKE = "-j8"


================================================================================
## STEP 7 — BUILD
================================================================================

    source poky/oe-init-build-env build-pi5
    bitbake mypi-image

  First build: 1-4 hours depending on machine.
  Subsequent builds: Much faster (sstate-cache reuse).

  Output image:
    build-pi5/tmp/deploy/images/raspberrypi5/mypi-image-raspberrypi5.rootfs.wic.bz2


================================================================================
## STEP 8 — FLASH TO SD CARD
================================================================================

    # Find your SD card device
    lsblk

    # Flash using bmaptool (fast)
    sudo bmaptool copy \
      build-pi5/tmp/deploy/images/raspberrypi5/mypi-image-raspberrypi5.rootfs.wic.bz2 \
      /dev/sdX

    # OR using dd
    bunzip2 -k mypi-image-raspberrypi5.rootfs.wic.bz2
    sudo dd if=mypi-image-raspberrypi5.rootfs.wic of=/dev/sdX bs=4M status=progress
    sudo sync


================================================================================
## STEP 9 — CONNECT
================================================================================

    ssh root@pi5.local

  No password needed. Pi5 auto-connects to WiFi G1 on every boot.


================================================================================
## KNOWN ISSUES & FIXES (Scarthgap Specific)
================================================================================

  Issue 1 | nss-mdns -> libnss-mdns
    Package was renamed in scarthgap.
    Use: libnss-mdns  (NOT nss-mdns)

  Issue 2 | WiFi firmware requires license acceptance
    Add to local.conf:
      LICENSE_FLAGS_ACCEPTED += "synaptics-killswitch"

  Issue 3 | dhcpcd fails without usrmerge
    systemd requires usrmerge feature in scarthgap.
    Add to local.conf:
      DISTRO_FEATURES:append = " systemd wifi usrmerge"


================================================================================
## LAYER ARCHITECTURE (Reference)
================================================================================

  test-pi5/
  ├── poky/                    <- Yocto core (DO NOT EDIT)
  ├── meta-openembedded/       <- OE community layers (DO NOT EDIT)
  ├── meta-raspberrypi/        <- RPi BSP (DO NOT EDIT)
  ├── meta-mypi/               <- YOUR layer (all changes go here)
  │   ├── conf/layer.conf
  │   ├── recipes-connectivity/wifi-config/
  │   ├── recipes-core/images/
  │   └── recipes-extended/openssh/
  └── build-pi5/               <- Build output (generated)
      └── conf/
          ├── bblayers.conf
          └── local.conf


================================================================================
END OF QUICK REFERENCE
================================================================================
