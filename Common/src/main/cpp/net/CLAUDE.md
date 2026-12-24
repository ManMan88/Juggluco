# Networking (Common/src/main/cpp/net)

Three separate things: the **mirror** between Juggluco devices, the **web server** (xDrip/Nightscout compatible), and
**uploads** (Nightscout, LibreView, Clarity). Read `../CLAUDE.md` first for storage and units.
Facts were read from the code, not tested on a network.

## Mirror

| File | Role |
|---|---|
| `backup.cpp` | accepts connections (`serverloop`), checks the host |
| `Connect.hpp`, `TCPConnect.hpp`, `ICE/ICEConnect.hpp` | connection classes |
| `sendcommands.cpp` | builds messages (`Connect::senddata`) |
| `getcommand.cpp` | receives and applies them (`Connect::interpret`) |
| `comtypes.hpp` | command numbers and message structs |
| `mirrorvalidate.hpp` | checks lengths and file names (no absolute path, no `..`) |
| `passhost.hpp`, `../datbackup.*` | hosts, and what each still has to receive |

- Default port: 9996 plus the Android user id. It can be changed in the app.
- The payload is raw bytes of the mapped files, at an offset. Struct layouts are therefore a **protocol**: changing one
  breaks mirrors with another version. Do not renumber commands or change message structs.
- After changing data that a mirror needs, call `backup->wakebackup(...)` with the right flag (`wakestream`, `wakenums`, ...).
- Commands that write are accepted only from hosts set to receive from.

Encryption: ASCON-128a (`../LibAscon`), used when a password is set. Do not change the format: both devices must agree.

### ICE (connection through NAT), `ICE/`

- `ICE.cpp` exchanges addresses over HTTPS, port 6789, with a server from the list in `../include/jugglucoconnect.h`
  (server: github.com/j-kaltes/jugglucoconnect). It uses `../libjuice` and Google's STUN server. `ICE_data.cpp` adds reliable
  delivery over UDP.
- Its server addresses are private to the author and not in the public repo, so do not use ICE in own builds.
- Never commit real values in `jugglucoconnect.h`, `turnservers.hpp` or `twilio.hpp`.

## Web server, `watchserver/watchserver.cpp`

- HTTP on 17580 (`httpport`), HTTPS on 17581 (`sslport`, needs `useSSL` and a certificate: `fullchain.pem`, `privkey.pem`).
- `remotelyxdripserver` controls access to HTTP from other devices.
- Secret: `apisecret`, sent as an `api_secret` header (SHA-1), `token=`, or the first part of the path. Always set one.

Paths are handled in `watchcommands_impl`:

| Path | Use |
|---|---|
| `sgv.json`, `pebble`, `status.json` | xDrip style, used by watchfaces |
| `api/v1/`, `api/v2/` | Nightscout: `entries` (json, txt, tsv, csv, current), `treatments`, `status`, `properties` |
| `api/v3/` | Nightscout v3: `entries`, `treatments`, `food`, `status`, `lastModified`; `devicestatus` is empty |
| `x/` | Juggluco's own: `x/stream`, `x/history`, `x/scans`, `x/amounts`, `x/meals`, `x/activities`; options in `Getopts.hpp` |

- Other apps parse this output. Do not change field names, units, time formats or trend names as part of UI work.
- Values are calibrated when `DoCalibrate` is on (`getitems.hpp`).
- `delta` is the rate x 5, not the difference between two readings. An unknown rate gives 0.
- Also compiled into the command-line program, without JNI.

## Uploads

- Nightscout: `watchserver/uploader.cpp` (glucose) and `uploadtreatment.cpp` (amounts). HTTP is done in Java by
  `tk.glucodata.NightPost.upload`. Supports v1 and v3. Progress is kept per sensor (`nightiter`).
- LibreView: `libreview/`, together with the Java `Libreview` class.
- Dexcom Clarity: `clarity/`, experimental, off unless the CMake option `CLARITY` is on.
- These send medical data to outside services. Do not test with a real account.
