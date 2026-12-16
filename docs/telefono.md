# Telefono di destinazione

| Campo | Valore | Fonte |
|---|---|---|
| Produttore e modello | Google Pixel 8 Pro | plan.md A9 (Q8), dichiarato dall'utente |
| Android | 17 | plan.md A9 (Q8), dichiarato dall'utente |

Da confermare collegando il telefono:

```bash
adb shell getprop ro.product.manufacturer
adb shell getprop ro.product.model
adb shell getprop ro.build.version.release
```
