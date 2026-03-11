require recipes-core/images/core-image-minimal.bb

SUMMARY = "Minimal Pi5 image with WiFi auto-connect and SSH root login"

# Core packages needed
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

# Allow root login with empty password
EXTRA_IMAGE_FEATURES += "allow-empty-password empty-root-password ssh-server-openssh"
