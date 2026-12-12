# GoldBook

Live analýza trhu so zlatom z verejných dát Bybitu (XAUT, XAU, PAXG perpetual):

- order book: koľko čaká na nákup vs predaj (±0,1 % … celá kniha)
- market obchody: kto práve agresívne kupuje / predáva
- long/short účty, funding, open interest
- hĺbka trhu a najväčšie príkazy (steny)

Android (Galaxy Z Fold) aj Mac, spoločný kód v `shared/`.
Nie je to investičné odporúčanie, len prehľad dát.

## Android
APK: https://github.com/freerado-dev/goldbook/releases/download/latest/GoldBook.apk

## Mac
```
echo "alias goldbook-update='curl -fsSL https://raw.githubusercontent.com/freerado-dev/goldbook/main/mac/install.sh | bash'" >> ~/.zshrc
source ~/.zshrc
goldbook-update
```
