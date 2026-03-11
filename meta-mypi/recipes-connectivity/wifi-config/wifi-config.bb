SUMMARY = "WiFi configuration for Pi5 - connects to G1 on boot"
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"

SRC_URI = "file://wpa_supplicant.conf"

S = "${WORKDIR}"

inherit allarch

# wpa_supplicant is provided by meta-networking
RDEPENDS:${PN} = "wpa-supplicant"

do_install() {
    # Install wpa_supplicant config for wlan0
    install -d ${D}${sysconfdir}/wpa_supplicant/
    install -m 0600 ${WORKDIR}/wpa_supplicant.conf \
        ${D}${sysconfdir}/wpa_supplicant/wpa_supplicant-wlan0.conf

    # Enable wpa_supplicant@wlan0 systemd service at boot
    install -d ${D}${sysconfdir}/systemd/system/multi-user.target.wants/
    ln -sf /lib/systemd/system/wpa_supplicant@.service \
        ${D}${sysconfdir}/systemd/system/multi-user.target.wants/wpa_supplicant@wlan0.service
}

FILES:${PN} += " \
    ${sysconfdir}/wpa_supplicant/ \
    ${sysconfdir}/systemd/system/multi-user.target.wants/ \
"
