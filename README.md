# FlashAuction (Fabric-Client-Mod) - Made by Meinechickens
Reine Client-Mod fuer Minecraft 1.21.11: Keine Server-Rechte noetig, laeuft nur bei dir.
Sie liest die Chat-Meldung "Du hast <betrag> von <name> erhalten" mit, zaehlt pro Spieler
alle /pay-Zahlungen zusammen und zeigt eine gelbe Rangliste. Dein Item bleibt im Inventar.

## Bauen
Java 21 + Gradle 9.2 oder neuer:   gradle build   ->   build/libs/flashauction-1.1.0.jar
Die Versionen stehen in gradle.properties (aktuelle Werte: https://fabricmc.net/develop).

## Installieren
Fabric Loader + Fabric API installieren, JAR nach .minecraft/mods/ kopieren.

## Befehle (alle nur bei dir, "/flashauction" geht auch)
/fa                          Menue oeffnen (oder Taste K)
/fa start <minuten> [titel]  Auktion starten; Item in der Haupthand wird als Preis angezeigt
/fa end                      Sofort beenden -> Gewinner steht fest
/fa cancel                   Abbrechen
/fa announce                 Gewinner nochmal in den Chat schreiben

## Einstellungen: config/flashauction.json
payRegex             Muster fuer die Meldung (Gruppe 1 = Betrag, Gruppe 2 = Name)
currencySymbol       Zeichen hinter Betraegen
announceWinnerInChat Gewinner am Ende automatisch in den Chat schreiben
announceLeaderInChat Jeden neuen Fuehrenden in den Chat schreiben
