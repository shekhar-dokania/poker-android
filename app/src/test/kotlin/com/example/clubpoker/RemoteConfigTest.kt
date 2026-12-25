package com.example.clubpoker

import com.example.clubpoker.data.AppGateState
import com.example.clubpoker.data.RemoteConfig
import com.example.clubpoker.data.evaluateAppGate
import com.example.clubpoker.data.parseRemoteConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteConfigTest {

    @Test
    fun phoneEnabledDefaultsTrueWhenAbsentAndObeysKillSwitch() {
        val nMinus1 = parseRemoteConfig(
            """
            {
              "schema_version": 1,
              "auth": {
                "dev_login_enabled": false,
                "providers": {
                  "google": { "enabled": true }
                }
              }
            }
            """.trimIndent(),
        )
        assertNotNull(nMinus1)
        assertTrue(nMinus1!!.auth.phoneEnabled)

        val killSwitched = parseRemoteConfig(
            """
            {
              "schema_version": 1,
              "auth": {
                "providers": {
                  "phone": { "enabled": false }
                }
              }
            }
            """.trimIndent(),
        )
        assertNotNull(killSwitched)
        assertFalse(killSwitched!!.auth.phoneEnabled)

        val enabledExplicit = parseRemoteConfig(
            """
            {
              "schema_version": 1,
              "auth": {
                "providers": {
                  "phone": { "enabled": true }
                }
              }
            }
            """.trimIndent(),
        )
        assertNotNull(enabledExplicit)
        assertTrue(enabledExplicit!!.auth.phoneEnabled)
    }

    @Test
    fun parseRemoteConfigIsTolerantOfMissingUnknownAndUnsafeFields() {
        val raw = """
            {
              "schema_version": 1,
              "unknown_future_key": { "nested": true },
              "urls": {
                "terms_url": "javascript:alert(1)",
                "privacy_url": "https://legal.acekicker.app/privacy",
                "support_url": "mailto:help@acekicker.app"
              },
              "quick_seat": {
                "lookup_min_ms": 99999,
                "lookup_max_ms": 500
              },
              "limits": {
                "ws": {
                  "heartbeat_interval_ms": 500
                }
              }
            }
        """.trimIndent()
        val cfg = parseRemoteConfig(raw)
        assertNotNull(cfg)
        cfg!!
        assertEquals("https://acekicker.app/terms", cfg.urls.termsUrl)
        assertEquals("https://legal.acekicker.app/privacy", cfg.urls.privacyUrl)
        assertEquals("mailto:help@acekicker.app", cfg.urls.supportUrl)
        assertEquals(15_000L, cfg.quickSeat.lookupMinMs)
        assertEquals(15_000L, cfg.quickSeat.lookupMaxMs)
        assertEquals(2_000L, cfg.limits.ws.heartbeatIntervalMs)
    }

    @Test
    fun evaluateAppGateHandlesForceSoftAndMaintenance() {
        val base = RemoteConfig.DEFAULT
        val forceCfg = base.copy(android = base.android.copy(minSupportedBuild = 40, recommendedBuild = 45))
        assertTrue(evaluateAppGate(forceCfg, currentBuild = 38, isInActiveTable = false) is AppGateState.ForceUpdate)

        val softCfg = base.copy(android = base.android.copy(minSupportedBuild = 1, recommendedBuild = 45))
        assertTrue(evaluateAppGate(softCfg, currentBuild = 38, isInActiveTable = false) is AppGateState.SoftUpdate)
        assertEquals(AppGateState.None, evaluateAppGate(softCfg, currentBuild = 45, isInActiveTable = false))

        val maintCfg = base.copy(maintenance = base.maintenance.copy(enabled = true, allowActiveTables = true))
        assertTrue(evaluateAppGate(maintCfg, currentBuild = 45, isInActiveTable = false) is AppGateState.Maintenance)
        assertEquals(AppGateState.None, evaluateAppGate(maintCfg, currentBuild = 45, isInActiveTable = true))
    }
}
