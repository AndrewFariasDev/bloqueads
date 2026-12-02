<div align="center">

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_foreground.png" alt="BloqueAds icon" width="112" />

# BloqueAds

**Bloqueador de anuncios a nivel de sistema para Android basado en DNS Sinkholing**

[![Android](https://img.shields.io/badge/Android-7.0%2B%20(API%2024%2B)-1E6B52?style=flat-square&logo=android&logoColor=white)](https://developer.android.com)
[![Java](https://img.shields.io/badge/Java-17-1C1D20?style=flat-square&logo=openjdk&logoColor=white)](https://openjdk.org/)
[![License](https://img.shields.io/badge/License-GPL--3.0-262930?style=flat-square)](LICENSE)
[![DNS Sinkhole](https://img.shields.io/badge/Filtering-Local%20DNS%20Sinkhole-1E6B52?style=flat-square)](#arquitectura-y-c%C3%B3mo-funciona)
[![Ko-fi](https://img.shields.io/badge/Ko--fi-Apoyar%20el%20proyecto-262930?style=flat-square&logo=ko-fi&logoColor=white)](https://ko-fi.com/andrewfariasdev)

[Descargar última versión (APK)](https://github.com/AndrewFariasDev/bloqueads/releases) · [Privacidad](#privacidad-y-seguridad) · [Compilar](#compilaci%C3%B3n-y-pruebas) · [Apoyar el proyecto](#apoyar-el-proyecto)

</div>

---

## Descripción

**BloqueAds** es un bloqueador de anuncios y rastreadores a nivel de sistema para Android escrito en **Java puro**, siguiendo arquitectura **MVC** y con una interfaz oscura minimalista construida **100% de forma programática** (sin archivos `res/layout/*.xml` ni código Kotlin).

En lugar de enrutar todo el tráfico de internet del dispositivo, crea un túnel VPN local exclusivo para consultas DNS y devuelve `0.0.0.0` (o `::` en IPv6) para dominios publicitarios, rastreadores y servidores de evasión.

## Características principales

- **VPN local exclusiva para DNS:** `AdBlockVpnService` captura únicamente consultas DNS (puerto UDP 53 sobre IPv4 e IPv6) y rutas específicas de resolvers públicos para neutralizar evasiones DoH/DoT, sin enrutar tráfico TCP general.
- **Lista integrada de ~360,980 dominios:** combina **AdGuard DNS Filter**, **HaGeZi Multi PRO++** y **HaGeZi Encrypted DNS (DoH/DoT) Bypass** en `app/src/main/assets/blocklist.txt`, cargados en memoria (`HashSet<String>`) en segundo plano.
- **Actualización de filtros en línea:** descarga, fusiona y poda listas actualizadas directamente desde **Ajustes** con recarga en caliente (`ACTION_RELOAD_RULES`) sin reinstalar el APK.
- **CNAME Uncloaking:** inspecciona registros `CNAME` en las respuestas upstream para bloquear alias que redirigen a dominios publicitarios.
- **Mitigación de evasión DoH/DoT:** responde `NXDOMAIN` al dominio canary de Firefox (`use-application-dns.net`) y envía TCP `RST` ante conexiones directas por IP hacia resolvers DoH/DoT conocidos.
- **Failover DNS upstream:** reenvía consultas legítimas a `8.8.8.8:53` con respaldo automático en `1.1.1.1:53`.
- **Lista blanca y Split Tunneling:** permite excluir dominios específicos y aplicaciones instaladas para que no pasen por la VPN.
- **Quick Settings Tile e inicio automático:** acceso rápido desde el panel de notificaciones de Android (`AdBlockTileService`) e inicio automático opcional al encender el teléfono (`BootReceiver`).

## Arquitectura y cómo funciona

```text
app/src/main/java/com/bloqueads/
├── MainActivity.java                 # Activity principal, barras del sistema e inicio
├── controller/
│   └── VpnController.java            # Coordina MainView, permisos VPN/notificaciones y servicio
├── model/
│   ├── AdBlockFilter.java            # HashSet en memoria, whitelist, heurísticas SDK/CDN
│   ├── UserPreferences.java          # Persistencia (whitelist, apps excluidas, auto-inicio)
│   └── VpnState.java                 # Estado observable y contadores DNS en tiempo real
├── network/
│   ├── AdBlockVpnService.java        # VpnService TUN, bucle de lectura y enrutamiento DNS
│   ├── AdBlockTileService.java       # Quick Settings Tile de Android
│   ├── BlocklistUpdater.java         # Descarga, fusión y poda de listas en línea
│   ├── BootReceiver.java             # Auto-inicio tras BOOT_COMPLETED
│   ├── DnsPacket.java                # Parser RFC 1035, sinkhole (0.0.0.0/::), CNAME y NXDOMAIN
│   ├── DnsUpstreamForwarder.java     # Socket UDP protegido con failover 8.8.8.8 -> 1.1.1.1
│   ├── IpUdpPacket.java              # Parser/builder IPv4 e IPv6 + UDP con checksums
│   └── TcpResetPacket.java           # Generador TCP RST/RST+ACK para bloqueo DoH directo
└── view/
    ├── MainView.java                 # UI oscura 100% programática y animación de bienvenida
    ├── SettingsDialogs.java          # Diálogos de Ajustes, lista blanca y Split Tunneling
    └── ShieldControlView.java        # Medallón vectorial Canvas con animaciones suaves
```

## Privacidad y seguridad

- **100% local:** el análisis y bloqueo DNS ocurren íntegramente en el dispositivo.
- **Cero telemetría:** no contiene SDKs de analítica ni publicidad, no almacena historial de navegación en disco y declara `android:allowBackup="false"`.
- **Logs solo en depuración:** las trazas de dominios consultados en Logcat están protegidas bajo `BuildConfig.DEBUG`.
- **Nota de alcance:** el bloqueo por DNS no puede filtrar anuncios *first-party* servidos desde el mismo dominio que el contenido (p. ej. feeds de YouTube/Instagram/TikTok). Las consultas DNS permitidas se reenvían por UDP 53 hacia `8.8.8.8` / `1.1.1.1`.

## Compilación y pruebas

```powershell
# Ejecutar pruebas unitarias
.\gradlew.bat testDebugUnitTest

# Compilar APK de depuración
.\gradlew.bat assembleDebug

# Compilar APK release minificado con R8
.\gradlew.bat assembleRelease
```

Para publicar una versión firmada, alinea y firma `app\build\outputs\apk\release\app-release-unsigned.apk` con tu propio *keystore* local (`zipalign` + `apksigner`) sin subir archivos `.jks` ni `.keystore` al repositorio.

## Apoyar el proyecto

**BloqueAds** es gratuito, de código abierto y sin telemetría ni anuncios. Si te resulta útil y quieres apoyar su desarrollo y mantenimiento, puedes invitarme un café en Ko-fi:

- [Apoyar en Ko-fi (`ko-fi.com/andrewfariasdev`)](https://ko-fi.com/andrewfariasdev)

## Licencia y atribución

Este proyecto se distribuye bajo la licencia **GNU General Public License v3.0 (GPL-3.0)** — consulta [LICENSE](LICENSE).

La lista de dominios incluida en `app/src/main/assets/blocklist.txt` deriva de:
- [AdGuard DNS Filter](https://github.com/AdguardTeam/AdGuardSDNSFilter) (GPL-3.0)
- [HaGeZi DNS Blocklists — Multi PRO++ & DoH Bypass](https://github.com/hagezi/dns-blocklists) (GPL-3.0)
