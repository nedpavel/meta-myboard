SUMMARY = "Applikation des Applikationsingenieurs (PHP) unter /icn/ und im Firefox-Kiosk"
DESCRIPTION = "Die Web-Applikation des Applikationsingenieurs (PHP, Datenbank \
icn) unter http://<pixy>/icn/ in Apache, dazu icn-app-kiosk.service, der sie \
im Firefox-Kiosk auf dem Bildschirm zeigt - anstelle der Mock-up-Oberflaeche \
myboard-webgui (/gui/). Welche Oberflaeche nach dem Start laeuft, setzt \
MYBOARD_OBERFLAECHE im Image; am Geraet umschalten mit 'oberflaeche icn|web'."
# Das Rezept selbst ist MIT wie der Layer; was es einpackt, ist die
# Applikation des Kunden - deshalb CLOSED.
LICENSE = "CLOSED"

SRC_URI = " \
    file://icn-app-apache.conf \
    file://icn-app-kiosk.service \
    file://platzhalter.php \
"
S = "${UNPACKDIR}"

inherit allarch systemd

# Ein- und ausgeschaltet wird der Kiosk vom Image (MYBOARD_OBERFLAECHE,
# myboard-image.bb) und am Geraet von 'oberflaeche'
SYSTEMD_SERVICE:${PN} = "icn-app-kiosk.service"
SYSTEMD_AUTO_ENABLE:${PN} = "disable"

# Die Applikation gehoert dem Kunden und liegt deshalb nicht im
# (oeffentlichen) Layer, sondern daneben - ein Verzeichnis mit seinen
# Dateien, index.php zuoberst. Den Pfad setzt local.conf:
#   ICN_APP_DIR = "${TOPDIR}/../private/icn-app"
# Fehlt es oder ist es leer, kommt unter /icn/ eine Platzhalterseite.
ICN_APP_DIR ??= ""
ICN_APP_WWW = "${datadir}/icn-app/www"

# Neu bauen, wenn sich eine Datei der Applikation aendert (bitbake prueft
# ein Verzeichnis Datei fuer Datei)
python () {
    import os
    pfad = d.getVar("ICN_APP_DIR")
    if pfad:
        d.appendVarFlag("do_install", "file-checksums",
                        " %s:%s" % (pfad, os.path.isdir(pfad)))
}

do_install() {
    install -d ${D}${ICN_APP_WWW}
    if [ -n "${ICN_APP_DIR}" ] && [ -d "${ICN_APP_DIR}" ] && \
       [ -n "$(ls -A "${ICN_APP_DIR}" 2>/dev/null)" ]; then
        # ohne Versionsverwaltung und Editor-Reste; Besitzer root,
        # lesbar fuer php-fpm (nobody)
        tar -C "${ICN_APP_DIR}" --exclude=.git --exclude=.svn --exclude='*~' -cf - . \
            | tar -C ${D}${ICN_APP_WWW} --no-same-owner -xf -
        find ${D}${ICN_APP_WWW} -type d -exec chmod 0755 {} +
        find ${D}${ICN_APP_WWW} -type f -exec chmod 0644 {} +
    else
        bbwarn "Applikation des Applikationsingenieurs fehlt (ICN_APP_DIR '${ICN_APP_DIR}') - unter /icn/ nur eine Platzhalterseite"
        install -m 0644 ${UNPACKDIR}/platzhalter.php ${D}${ICN_APP_WWW}/index.php
    fi

    install -d ${D}${sysconfdir}/apache2/conf.d
    install -m 0644 ${UNPACKDIR}/icn-app-apache.conf ${D}${sysconfdir}/apache2/conf.d/icn-app.conf

    install -d ${D}${systemd_system_unitdir}
    install -m 0644 ${UNPACKDIR}/icn-app-kiosk.service ${D}${systemd_system_unitdir}/
}

FILES:${PN} = " \
    ${ICN_APP_WWW} \
    ${sysconfdir}/apache2/conf.d/icn-app.conf \
    ${systemd_system_unitdir}/icn-app-kiosk.service \
"

# myboard-lamp: Apache, php-fpm, MariaDB mit icn und php.ini (Socket);
# browser-kiosk: Firefox, matchbox, /etc/browser-xinitrc
RDEPENDS:${PN} = "myboard-lamp browser-kiosk"
