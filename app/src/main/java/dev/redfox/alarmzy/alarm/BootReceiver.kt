package dev.redfox.alarmzy.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import dev.redfox.alarmzy.data.local.dao.AlarmDao
import dev.redfox.alarmzy.data.repository.AlarmRepositoryImpl
import dev.redfox.alarmzy.domain.model.Alarm
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject
import dev.redfox.alarmzy.clock.StopwatchEngine
import dev.redfox.alarmzy.clock.TimerEngine
import dev.redfox.alarmzy.widget.ClockWidgetStore

@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject
    lateinit var alarmDao: AlarmDao

    @Inject
    lateinit var alarmScheduler: AlarmScheduler

    @Inject
    lateinit var timerEngine: TimerEngine

    @Inject
    lateinit var stopwatchEngine: StopwatchEngine

    @Inject
    lateinit var clockWidgetStore: ClockWidgetStore

    override fun onReceive(context: Context, intent: Intent) {
        // Also runs after an app update, so alarms are re-armed even if the user never opens the app.
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        // Re-arm AND re-show: reboot clears every alarm and notification.
        timerEngine.rearmAfterBoot()
        stopwatchEngine.refresh()

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // The clock widget's minute tick is an AlarmManager alarm too.
                clockWidgetStore.refreshWidgets()

                val enabledAlarms = alarmDao.getAllEnabledAlarms()
                for (entity in enabledAlarms) {
                    // Its day passed while the phone was off: switch it off rather than ring late.
                    if (with(AlarmRepositoryImpl) { entity.isExpired() }) {
                        alarmDao.setAlarmEnabled(entity.id, false)
                        continue
                    }
                    val nextTrigger = with(AlarmRepositoryImpl) { entity.nextTrigger() }
                    alarmDao.updateNextTriggerTime(entity.id, nextTrigger)

                    val alarm = Alarm(
                        id = entity.id,
                        hour = entity.hour,
                        minute = entity.minute,
                        isEnabled = true,
                        repeatMode = with(AlarmRepositoryImpl) { entity.repeatMode() },
                        ringtoneUri = entity.ringtoneUri,
                        nextTriggerTimeMillis = nextTrigger
                    )
                    alarmScheduler.schedule(alarm)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
