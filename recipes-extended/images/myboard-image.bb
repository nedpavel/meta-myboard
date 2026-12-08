require recipes-extended/images/core-image-full-cmdline.bb

# --- Boot: UEFI (Pixy 1000, Apollo Lake) -----------------------------------
# Das Pixy 1000 bootet 64-bit-UEFI; ein Legacy-PC-BIOS-Image wuerde dort
# nicht starten. Gebootet wird ueber den Fallback-Pfad EFI/BOOT/bootx64.efi,
# weil auf dem Geraet keine EFI-Variablen verfuegbar sind (efivarfs fehlt).
#
# Das alte INC-100 (Legacy-BIOS) wird auf dem Branch 'main' weitergepflegt
# und nutzt dort myboard-cfast.wks mit bootimg-pcbios.
WKS_FILE = "pixy1000-efi.wks"
EFI_PROVIDER = "grub-efi"
WKS_FILE_DEPENDS:append = " grub-efi"

#IMAGE_FSTYPES:append = " img.bz2"

#IMAGE_TYPEDEP:img = "wic"

#IMAGE_CMD:img () {
#	install -m 0644 "${IMGDEPLOYDIR}/${IMAGE_LINK_NAME}.wic" \
#			"${IMGDEPLOYDIR}/${IMAGE_LINK_NAME}.img"
#}


IMAGE_INSTALL:remove = "ovmf"
RRECOMMENDS:${PN}:remove = "ovmf"
RDEPENDS:${PN}:remove = "ovmf"

RRECOMMENDS:${PN}:remove:x86 = "ovmf"
RRECOMMENDS:${PN}:remove:i686 = "ovmf"

RDEPENDS:${PN}:remove:x86 = "ovmf"
RDEPENDS:${PN}:remove:i686 = "ovmf"


IMAGE_INSTALL:append = " kernel-modules"
IMAGE_INSTALL:append = " \
    xf86-video-fbdev \
    xf86-video-modesetting \
    xorg-conf-myboard \
    "
IMAGE_INSTALL:append = " udev-rules-myboard"
# Preset-Regel, die getty@tty1 deaktiviert (tty1 gehoert der Oberflaeche)
IMAGE_INSTALL:append = " getty-disable"
# MVB: die beiden nachgebauten Kernelmodule fuer die PCIe-Karte
# (1204:EC30) und die Diagnosewerkzeuge. Ohne Anwendung und ohne
# Bibliothek des Herstellers — gedacht fuer ein Image, mit dem am Bus
# gemessen wird.
#
# Die alten Rezepte pixymvbip und libmvb sind entfallen: sie bedienen die
# LPC/ISA-Anbindung des INC-100, das Pixy 1000 bindet MVB ueber PCIe an.
# Wer sie braucht, findet sie in der Historie des Branches pixy1000.
IMAGE_INSTALL:append = " packagegroup-pixy-mvb"
# Dazu tm_replay, eine Logikpruefung des Treibers ohne Hardware:
# IMAGE_INSTALL:append = " packagegroup-pixy-mvb-tests"
IMAGE_INSTALL:append = " nfs-utils"
IMAGE_INSTALL:append = " nfs-devmount"
IMAGE_INSTALL:append = " timesync-myboard"
IMAGE_INSTALL:append = " tzdata"
# LAMP (bis 2026-10 nginx + SQLite): Apache 2.4 mit PHP ueber php-fpm,
# MariaDB 11.4 (MySQL-kompatibel, Port 3306 auch ueber das Netz) und
# phpMyAdmin (http://<pixy>/phpmyadmin/). Apache und phpMyAdmin kommen aus
# meta-openembedded/meta-webserver, MariaDB aus meta-oe; myboard-lamp zieht
# sie nach und bringt Konfiguration, Datenbank myboard und Benutzer mit.
# myboard-web bringt die Seiten (Datenstrom-Empfang + Anzeige) mit.
IMAGE_INSTALL:append = " myboard-lamp php-cli perl myboard-web"
# streamd nimmt dauerhaft offene Datenstroeme per TCP (Port 9100) entgegen
# und schreibt sie in MariaDB (60 Transaktionen/s) — ueber PHP-FPM ist das
# nicht moeglich, da FPM einen Request erst vollstaendig entgegennimmt,
# bevor er das Skript erreicht.
IMAGE_INSTALL:append = " streamd"
# Hardkeys der Front: je Druck eine Zeile in icn.tasten
IMAGE_INSTALL:append = " myboard-tasten"

# Browser-Betrieb: Firefox ESR im Kiosk-Modus (Oberflaechen /icn/ und
# /gui/, beliebige Seiten mit "browser-start") (bis 2026-10 surf/WebKitGTK). Firefox
# kommt aus meta-browser/meta-firefox. matchbox-wm wird gebraucht, weil ein
# GTK-Fenster ohne Window-Manager den Bildschirm nicht fuellt.
IMAGE_INSTALL:append = " firefox matchbox-wm browser-kiosk"

# Web-Oberflaeche (Mock-up) als HTML/JavaScript unter http://<pixy>/gui/,
# mit Hintergrund-Dienst myboard-webgui-api. 'oberflaeche web' schaltet am
# Geraet den Firefox-Kiosk (myboard-webgui-kiosk) ein, 'oberflaeche icn'
# zurueck zur Applikation.
IMAGE_INSTALL:append = " myboard-webgui myboard-webgui-kiosk"

# Applikation des Applikationsingenieurs (PHP) unter http://<pixy>/icn/,
# dazu ihr Firefox-Kiosk ('oberflaeche icn'). Die Dateien holt icn-app aus
# ICN_APP_DIR (local.conf, ausserhalb des oeffentlichen Layers); ohne sie
# zeigt /icn/ eine Platzhalterseite.
IMAGE_INSTALL:append = " icn-app"
ICN_APP_DIR ??= ""

# Oberflaeche auf dem Bildschirm nach dem Start (am Geraet jederzeit
# umschaltbar mit 'oberflaeche icn|web'):
#   icn  Applikation des Applikationsingenieurs im Firefox-Kiosk (/icn/);
#        fehlt sie (ICN_APP_DIR leer oder nicht da), startet web
#   web  Mock-up-Oberflaeche im Firefox-Kiosk (/gui/)
MYBOARD_OBERFLAECHE ??= "icn"
# 'systemctl preset-all' (IMAGE_PREPROCESS_COMMAND, nach diesem Schritt)
# schaltet jeden Dienst mit Preset "enable" ein. Deshalb neben den Links
# eine eigene Preset-Datei, die vor den 98-*.preset der Pakete gilt.
ROOTFS_POSTPROCESS_COMMAND:append = " oberflaeche_vorgabe;"
oberflaeche_vorgabe() {
    wahl="${MYBOARD_OBERFLAECHE}"
    if [ "$wahl" = icn ] && ! { [ -n "${ICN_APP_DIR}" ] && [ -d "${ICN_APP_DIR}" ] && \
                                [ -n "$(ls -A "${ICN_APP_DIR}" 2>/dev/null)" ]; }; then
        bbwarn "MYBOARD_OBERFLAECHE = icn, aber die Applikation fehlt (ICN_APP_DIR '${ICN_APP_DIR}') - nach dem Start laeuft die Mock-up-Oberflaeche (web)"
        wahl=web
    fi
    case "$wahl" in
        icn) an=icn-app-kiosk.service ;;
        web) an=myboard-webgui-kiosk.service ;;
        *)   bbfatal "MYBOARD_OBERFLAECHE: icn oder web - nicht '$wahl'" ;;
    esac
    wants=${IMAGE_ROOTFS}${sysconfdir}/systemd/system/multi-user.target.wants
    preset=${IMAGE_ROOTFS}${systemd_unitdir}/system-preset/90-myboard-oberflaeche.preset
    mkdir -p $wants $(dirname $preset)
    echo "# Oberflaeche nach dem Start: $wahl (MYBOARD_OBERFLAECHE, myboard-image.bb)" > $preset
    for u in icn-app-kiosk.service myboard-webgui-kiosk.service; do
        [ -f ${IMAGE_ROOTFS}${systemd_system_unitdir}/$u ] || continue
        if [ $u = $an ]; then
            ln -sf ${systemd_system_unitdir}/$u $wants/$u
            echo "enable $u" >> $preset
        else
            rm -f $wants/$u
            echo "disable $u" >> $preset
        fi
    done
    bbnote "Oberflaeche nach dem Start: $wahl ($an)"
}

# Board timezone = build host's zone (Europe/Zurich). NTP/timesyncd only syncs
# the UTC clock; the timezone is a separate static setting that controls how the
# local time (and thus the GUI clock) is displayed.
# Auf tty1 laeuft die Oberflaeche (Firefox-Kiosk, Xorg :0 vt1). Lief dort
# zusaetzlich ein getty, beanspruchten zwei Dienste dieselbe Konsole und
# systemd beendete die Oberflaeche per SIGTERM (ExecMainStatus=15, Result=success,
# keine Neustarts) — der Bildschirm blieb schwarz, Xorg startete nie,
# und es entstand nicht einmal ein Xorg.0.log. Von Hand funktionierte
# derselbe Aufruf, weil dann kein Konflikt bestand.
# Dasselbe Problem gab es bereits beim INC-100.
# Der Symlink muss NACH 'systemctl preset-all' entfernt werden: preset-all
# laeuft spaeter in do_rootfs und legt getty@tty1 sonst wieder an (im
# Log nachweisbar: "Created symlink ... getty.target.wants/getty@tty1.service").
# ROOTFS_POSTPROCESS_COMMAND:append haengt den Schritt ans Ende der Kette.
ROOTFS_POSTPROCESS_COMMAND:append = " disable_getty_tty1;"
disable_getty_tty1() {
    rm -f ${IMAGE_ROOTFS}${sysconfdir}/systemd/system/getty.target.wants/getty@tty1.service
    rm -f ${IMAGE_ROOTFS}${systemd_system_unitdir}/getty.target.wants/getty@tty1.service
}

ROOTFS_POSTPROCESS_COMMAND += "set_board_timezone;"
set_board_timezone() {
    ln -sf /usr/share/zoneinfo/Europe/Zurich ${IMAGE_ROOTFS}${sysconfdir}/localtime
    echo "Europe/Zurich" > ${IMAGE_ROOTFS}${sysconfdir}/timezone
}

# Hinweise zu einzelnen Paketen der folgenden Liste:
#   iproute2-ss  "ss" liegt in einem eigenen Unterpaket und kommt mit
#                iproute2 allein NICHT mit.
#   net-tools    netstat, ifconfig, route — klassische Netzwerkwerkzeuge.
#   (sqlite3     bis 2026-10 fuer den Verlauf; jetzt MariaDB, siehe oben.
#                libsqlite3 kann als Abhaengigkeit anderer Pakete bleiben.)
#
# Hinweis zur Touchscreen-Kalibrierung (xinput-calibrator weiter unten):
# Unter X11 bedient libinput den PenMount, NICHT tslib. tslib wirkt nur bei
# Anwendungen, die direkt auf den Framebuffer gehen — eine mit ts_calibrate
# erzeugte Kalibrierung bliebe hier also wirkungslos. xinput_calibrator
# ermittelt die Transformationsmatrix, die in
# /etc/X11/xorg.conf.d/50-touchscreen.conf eingetragen wird.
IMAGE_INSTALL:append = " \
	ethtool \
	curl \
	iproute2 \
	iproute2-tc \
	iproute2-ss \
	net-tools \
	iptables \
	libftdi \
	alsa-utils \
	alsa-state \
	alsa-plugins \
	xinput-calibrator \
	tslib \
	tslib-calibrate \
	tslib-tests \
	systemd \
	systemd-analyze \
	systemd-extra-utils \
	udev \
	nano \
	e2fsprogs \
	e2fsprogs-e2fsck \
	e2fsprogs-mke2fs \
	util-linux \
	volatile-binds \
	i2c-tools \
	usbutils \
	pciutils \
	lsof \
	strace \
	gdb \
	python3 \
	python3-pyserial \
	watchdog \
	network-pixy1000 \
    	xserver-xorg \
    	xf86-input-evdev \
    	xf86-input-libinput \
    	xinit \
    	libxcb \
    	libx11 \
    	libxext \
    	libxrender \
    	libxi \
    	libxkbcommon \
    	xserver-xorg-extension-glx \
    	xserver-xorg-extension-dri2 \
    	fontconfig \
    	ttf-dejavu-sans \
	libgl-mesa \
	libegl-mesa \
	mesa \
	mesa-megadriver \
	libgles2-mesa \
	libepoxy \
	"


SUMMARY = "MyBoard Image"
