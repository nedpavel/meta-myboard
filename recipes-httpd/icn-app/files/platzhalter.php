<?php
/* Platzhalter fuer /icn/: das Image wurde ohne die Applikation des
   Applikationsingenieurs gebaut (ICN_APP_DIR in local.conf, Rezept icn-app). */
header('Content-Type: text/html; charset=utf-8');
?><!doctype html>
<html lang="de">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>ICN-Applikation fehlt</title>
<style>
  body { margin: 0; font: 20px/1.45 sans-serif; background: #f2f2f2; color: #222; }
  main { max-width: 760px; margin: 8vh auto; padding: 0 24px; }
  h1 { font-size: 30px; margin: 0 0 16px; }
  code { background: #e2e2e2; padding: 1px 6px; border-radius: 4px; }
  a.knopf { display: inline-block; margin-top: 20px; padding: 14px 26px; background: #c60018;
            color: #fff; text-decoration: none; border-radius: 6px; font-weight: bold; }
</style>
</head>
<body>
<main>
  <h1>ICN-Applikation fehlt in diesem Image</h1>
  <p>Hier läuft die Applikation des Applikationsingenieurs, sobald sie im Image ist.
     Dazu ihre Dateien nach <code>~/Embedded/private/icn-app/</code> legen
     (<code>index.php</code> zuoberst) und das Image neu bauen.</p>
  <p>Zum Ausprobieren ohne neues Image: die Dateien per WinSCP oder <code>scp</code>
     nach <code>/usr/share/icn-app/www/</code> auf dem Pixy kopieren.</p>
  <a class="knopf" href="/gui/">Zur Mock-up-Oberfläche</a>
</main>
</body>
</html>
