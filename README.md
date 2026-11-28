# BZ Flipper (Fabric 26.2, client-side) - Bazaar flipping

Upload everything in this zip to the root of a NEW GitHub repo (keep the folders), open the Actions tab ->
build -> download the bzflipper-jar artifact, and put the jar (plus Fabric API) in your mods folder.
It is a separate mod from AH Flipper; both can be installed together (different commands and ports).

Commands (not /bz, that is Hypixel's own): /bzflip on | off | stop | status | debug | ui | auto on|off | purse <n>
Control panel: http://localhost:8766 (type /bzflip ui). Settings are also in config/bzflipper.json.
Alert-only mode is the default; /bzflip auto on makes it click Bazaar menus (bannable on Hypixel).
