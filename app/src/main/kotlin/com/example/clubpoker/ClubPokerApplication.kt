package com.example.clubpoker

import android.app.Application
import com.example.clubpoker.data.SentryScrubber
import io.sentry.SentryOptions
import io.sentry.android.core.SentryAndroid

class ClubPokerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val dsn = BuildConfig.SENTRY_DSN.trim()
        if (dsn.isNotEmpty()) {
            SentryAndroid.init(this) { options ->
                options.dsn = dsn
                options.environment = BuildConfig.SENTRY_ENVIRONMENT
                options.release = "club-poker-android@${BuildConfig.VERSION_NAME}+${BuildConfig.VERSION_CODE}"
                options.isSendDefaultPii = false
                options.isAttachScreenshot = false
                options.isAttachViewHierarchy = false
                options.beforeSend = SentryOptions.BeforeSendCallback { event, _ ->
                    SentryScrubber.scrubEvent(event)
                }
                options.beforeBreadcrumb = SentryOptions.BeforeBreadcrumbCallback { breadcrumb, _ ->
                    SentryScrubber.scrubBreadcrumb(breadcrumb)
                }
            }
        }
    }
}
