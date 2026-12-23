# Maestro E2E Automation Scaffolds

Hands-off Maestro end-to-end flows for **Ace Kicker** Android (`com.shekhardokania.clubpoker`).

Selector parity across Android and iOS is tracked in [`../docs/UI_TEST_IDS.md`](../docs/UI_TEST_IDS.md).

## 1. Install Maestro CLI

```bash
curl -Ls "https://get.maestro.mobile.dev" | bash
export PATH="$PATH:$HOME/.maestro/bin"
maestro --version
```

Verify a connected Android emulator or device:

```bash
adb devices
```

## 2. Build & Install the Debug APK

```bash
./gradlew :app:installDebug --no-daemon
```

> Release and sandbox builds ignore the `e2e_server_url` intent extra. Always run Maestro flows that override server URL against a **debug** APK (`BuildConfig.DEBUG == true`).

## 3. Launch Directly Against a Target Backend

The debug build accepts `--es e2e_server_url <URL>` in `MainActivity` before rendering:

```bash
# Local backend from Android Emulator (host loopback alias)
adb shell am start -n com.shekhardokania.clubpoker/com.example.clubpoker.MainActivity \
  --es e2e_server_url "http://10.0.2.2:8443"

# Staging backend
adb shell am start -n com.shekhardokania.clubpoker/com.example.clubpoker.MainActivity \
  --es e2e_server_url "https://staging-api.acekicker.app"
```

(`10.0.2.2`, `127.0.0.1`, and `localhost` cleartext HTTP traffic is already permitted in `app/src/main/res/xml/network_security_config.xml`.)

## 4. Run Maestro Flows

### Against local backend (`http://10.0.2.2:8443`)

```bash
maestro test maestro/01_auth_and_remote_config.yaml \
  -e E2E_SERVER_URL="http://10.0.2.2:8443" \
  -e E2E_PLAYER_NAME="QaHero"

# Run the entire suite sequentially
for f in maestro/0*.yaml; do
  maestro test "$f" \
    -e E2E_SERVER_URL="http://10.0.2.2:8443" \
    -e E2E_PLAYER_NAME="QaHero"
done
```

### Against staging (`https://staging-api.acekicker.app`)

```bash
maestro test maestro/01_auth_and_remote_config.yaml \
  -e E2E_SERVER_URL="https://staging-api.acekicker.app" \
  -e E2E_PLAYER_NAME="QaHero"
```

### Optional flow environment variables

| Variable | Default | Used By |
| --- | --- | --- |
| `E2E_SERVER_URL` | `http://10.0.2.2:8443` | All flows |
| `E2E_PLAYER_NAME` | `QaHero` | Auth & dependent flows |
| `E2E_TABLE_CODE` | `""` | `03_live_cash_hand_with_bot.yaml` (optional join code; falls back to Quick Seat) |
| `E2E_TOURNEY_INVITE_CODE` | `""` | `06_tournament_lobby_and_club_pool.yaml` (optional deep link `https://staging-api.acekicker.app/tourney/<code>`) |

## 5. Flow Inventory

1. `01_auth_and_remote_config.yaml` — Clean launch against `E2E_SERVER_URL`, verify Sandbox Quick Login controls and remote-config-driven auth UI, sign in, complete 18+ age gate, confirm Lobby loads.
2. `02_lobby_stats_and_notifications.yaml` — Open Stats from Lobby card & Open button, return to Lobby, open Notification bell, exercise `All` / `Action Needed` / `Unread` filter chips and `Mark all read` (when shown).
3. `03_live_cash_hand_with_bot.yaml` — Launch Quick Seat (or join via `E2E_TABLE_CODE`), take seat `table_seat_0` if unseated, confirm buy-in, verify hole cards tray / pot / Classic action buttons (`action_fold`, `action_check_call`, `action_bet_raise`) when active.
4. `04_background_reconnect_chaos.yaml` — Enter a live table, background the app with `Home`, wait briefly, resume without killing state, assert table stays recovered and `table_conn_banner` clears (optional network toggle step documented in flow comments).
5. `05_stats_free_vs_pro_paywall.yaml` — Navigate to `PlayerStatsScreen`, verify free/pro banner & `"Play a Hand"` CTA (when sample < threshold), open `StatsProPaywallSheet` via `stats_unlock_pass_btn`, verify comparison table & optional `stats_trial_btn`.
6. `06_tournament_lobby_and_club_pool.yaml` — Open tournament lobby (via Lobby card or optional invite deep link), verify `tourney_players_tab`, `tourney_register_btn` / `tourney_enter_table_btn` / `tourney_pending_badge` / `tourney_results_card` states cleanly.

## 6. Syntax Validation (No Device Required)

```bash
ruby -ryaml -e 'Dir["maestro/*.yaml"].sort.each { |f| YAML.load_stream(File.read(f)); puts "OK: #{f}" }'
```
