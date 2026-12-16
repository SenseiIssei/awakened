# Ressourcenpaket Awakened: Vertrag

Ziel: alle Ausrüstungsteile (Waffen, Schilde, Relikte, Rüstungen) sollen im Spiel eigene, richtig coole 3D-Modelle und
Texturen bekommen. Eigene Entwürfe, keine Nachbauten aus bestehenden Spielen. Minecraft Java 26.3, Vanilla-Client ohne Mods.

## Daten

`art/gear.json` (UTF-8): Liste `{id, name, type, realm, min, set, setName, unique, base, model, dye, flavor, passive, active}`.
Die Liste wächst noch (neue Prunkstücke mit `"prunk": true` kommen in `art/gear-new.json`, gleiches Format). Generatoren
lesen beide Dateien (die zweite darf fehlen) und müssen für jede Id von selbst etwas Passendes erzeugen: Reich bestimmt
Material, Farben, Motive; Art bestimmt die Form; Seltenheit (`min`), `unique` und `prunk` den Aufwand; die Id (Hash) die
Variation; Name, flavor, passive, active geben Ideen. Wichtige Stücke (LEGENDAER und höher, unique, prunk) von Hand ausgestalten.

Reiche und Stimmung: WRACK Sternenwrack (dunkle Sternenhülle, kaltes Blau, Plasma), TIDE Ertrunkene Stadt (Koralle, Muschel,
Türkis, Perle), COG Uhrwerkfestung (Messing, Zahnräder, Glut), BLOOD Blutkathedrale (schwarzes Eisen, Rubin, gotische Spitzen),
TOMB Titanengrab (Sandstein, Gold, Lapis, Runen), GOBLIN Goblinhöhle (Schrott, Zähne, grüne Glut), SPIDER Spinnenhöhle
(Chitin, Gift, Violett, Seide), CRYPT Vergessene Krypta (Knochen, Grabeisen, Geisterlicht), ICE Eispalast (Kristall, Silber),
INSECT Ameisennest (Chitin, Bernstein, Mandibeln), INFERNO Dämonenschloss (Obsidian, Lavarisse), VOID Die Leere (schwebende
Bruchstücke, Violett, Sternenriss), leer = ohne Reich (schlicht bis edel, Stahl, Leder, Mond, Sturm je nach Name).

## Ausgabe

`art/pack/` ist die Wurzel des Pakets. Nur unter `art/pack/assets/awakened/` schreiben (pack.mcmeta macht das Hauptprogramm).

- Gegenstand: `items/gear/<id>.json` (Item-Definition), Modelle `models/gear/...`, Texturen `textures/item/gear/...`.
  Alle Texturen für Gegenstandsmodelle müssen unter `textures/item/` liegen (Atlas), Größe Zweierpotenz, höchstens 64x64 je
  Datei (animiert: 16x(16*n) oder 32x(32*n) mit `.png.mcmeta`).
- Rüstung am Körper: `equipment/<asset>.json` mit den Ebenen `humanoid`, `humanoid_leggings` (und `humanoid_baby`),
  Texturen `textures/entity/equipment/humanoid/<asset>.png`, `.../humanoid_leggings/<asset>.png`. Vierfache Auflösung
  (256x128), klassisches 64x32-Layout.
- Helme: echtes 3D-Modell, das als Gegenstand auf dem Kopf sitzt (Anzeige `head`), dazu ein gutes Bild im Inventar.
- `art/index-waffen.json` bzw. `art/index-ruestung.json`: `{ "<id>": { "equip": null | "<asset>" | "" } }`.
  `equip` fehlt/null = kein Rüstungsteil, `"<asset>"` = Ebene am Körper, `""` = sitzt als 3D-Gegenstand auf dem Kopf.

## Format in 26.3

- Modellelemente: `from`/`to` zwischen -16 und 32, `rotation` mit `origin`, `axis`+`angle` (beliebiger Winkel) oder `x`,`y`,`z`
  zusammen, `light_emission` 0 bis 15 (leuchtet im Dunkeln), `faces` mit `uv` und `texture`. Im Vanilla-Jar steht alles zum
  Nachsehen: `~\.gradle\caches\fabric-loom\minecraftMaven\net\minecraft\minecraft-merged-deobf\26.3\minecraft-merged-deobf-26.3.jar`
  (assets/minecraft/items, models, equipment; javap unter `/c/Program Files/Java/jdk-26.0.2/bin/javap.exe`).
- Leistung: höchstens etwa 90 Elemente je Modell (Prunkstücke 140). Keine sich überdeckenden Flächen in derselben Ebene (Flackern).
- Bögen brauchen Spannstufen (`using_item`, `use_duration`), Armbrüste geladen/ungeladen, Schilde eine Block-Haltung
  (`using_item`), Dreizack und Speer Haltung beim Werfen/Zustoßen. Anzeige `gui`, `ground`, `fixed`, `firstperson_*`,
  `thirdperson_*` müssen sauber sitzen (Griff in der Hand!). Als Maß gelten die Vanilla-Werte aus `item/handheld`.
- Leuchtende Teile: `light_emission` 15 plus animierte Textur (mcmeta, interpolate).

## Prüfung

Vorschau selbst rendern (Python mit PIL/numpy, eigener kleiner Software-Renderer mit Tiefenpuffer, schräg von vorn, plus Ansicht
"in der Hand"), Kontaktbögen nach `art/vorschau/`. Bilder ansehen und nachbessern, bis es wirklich gut aussieht: klare
Silhouette, Materialkontrast, Leuchtakzente, keine Klötzchenhaufen. Außerdem ein Prüfskript: gültiges JSON, alle verwiesenen
Texturen und Modelle vorhanden, Grenzen eingehalten, jede Id abgedeckt.

Python 3 mit PIL 13 und numpy ist da. Keine Netzzugriffe, keine fremden Assets, keine Spieldateien ins Paket kopieren.
Der PC wird nebenbei zum Spielen genutzt: keine Dauerlast, kein Parallelrechnen.
Schreibstil in Dateien: Deutsch ohne Gedankenstriche, nirgends ein Hinweis auf eine KI.
