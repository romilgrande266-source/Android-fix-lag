# AyosLag

Helper app sa Android para sa lag at nagka-crash na apps.

## Ano ang kaya nito
- Ipakita ang libreng RAM, storage, init ng battery at tagal mula sa huling restart
- Magbabala kung alin doon ang posibleng sanhi ng lag
- Buksan ang settings para sa storage, Battery Saver at animation
- Auto Check: kada oras, mag-no-notify kapag may problema
- Boost animation: 0.5x para mas mabilis ang dating ng phone
- Pumili ng app na nagka-crash, tapos buksan ang App Info o Play Store nito

## Ano ang HINDI nito kaya
Hindi nito awtomatikong inaayos o pinapatay ang ibang apps. Hindi ito pinapayagan ng Android.

## Paano makuha ang APK
1. I-upload ang buong folder sa isang GitHub repository (branch `main`), kasama ang `.github`.
2. Hintaying matapos ang **Build APK** sa tab na **Actions**.
3. Sa phone, buksan ang **Releases** at i-download ang `AyosLag.apk`.
4. I-allow ang "Install unknown apps" para ma-install.

Debug build ito. Kapag may bagong version, maaaring kailangang i-uninstall muna ang luma.

## Animation speed
Kung wala pang Developer options: Settings > About phone > pindutin ang Build number nang 7 beses.
Sa Developer options, gawing 0.5x ang tatlong "animation scale".

Para gumana ang Boost button, i-run ito isang beses sa PC (naka-on ang USB debugging):

    adb shell pm grant com.ayoslag.app android.permission.WRITE_SECURE_SETTINGS

Hindi nito pinapataas ang FPS o bilis ng processor.

## Auto Check
Sa ilang brand ng phone, kailangang i-allow ang Autostart o "Unrestricted" na battery para tumuloy ito.
