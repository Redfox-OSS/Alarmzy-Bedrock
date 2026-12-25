package dev.redfox.alarmzy.data.repository

import dev.redfox.alarmzy.alarm.AlarmScheduler
import dev.redfox.alarmzy.data.local.dao.AlarmDao
import dev.redfox.alarmzy.data.local.dao.GroupDao
import dev.redfox.alarmzy.data.local.entity.GroupEntity
import dev.redfox.alarmzy.domain.model.Alarm
import dev.redfox.alarmzy.domain.model.AlarmGroup
import dev.redfox.alarmzy.domain.model.GroupIcon
import dev.redfox.alarmzy.domain.model.RepeatMode
import dev.redfox.alarmzy.domain.repository.GroupRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GroupRepositoryImpl @Inject constructor(
    private val groupDao: GroupDao,
    private val alarmDao: AlarmDao,
    private val alarmScheduler: AlarmScheduler
) : GroupRepository {

    override fun getAllGroupsWithAlarms(): Flow<List<AlarmGroup>> =
        groupDao.getAllGroupsWithAlarms().map { groupsWithAlarms ->
            groupsWithAlarms.map { gwa ->
                AlarmGroup(
                    id = gwa.group.id,
                    name = gwa.group.name,
                    isEnabled = gwa.group.isEnabled,
                    color = gwa.group.color,
                    icon = GroupIcon.fromKey(gwa.group.icon),
                    ringtoneUri = gwa.group.ringtoneUri,
                    ringtoneName = gwa.group.ringtoneName,
                    alarms = gwa.alarms.map { entity ->
                        Alarm(
                            id = entity.id,
                            hour = entity.hour,
                            minute = entity.minute,
                            label = entity.label,
                            isEnabled = entity.isEnabled,
                            repeatMode = with(AlarmRepositoryImpl) { entity.repeatMode() },
                            ringtoneUri = entity.ringtoneUri,
                            ringtoneName = entity.ringtoneName,
                            vibrationEnabled = entity.vibrationEnabled,
                            snoozeDurationMinutes = entity.snoozeDurationMinutes,
                            gradualVolumeIncrease = entity.gradualVolumeIncrease,
                            groupId = entity.groupId,
                            groupName = gwa.group.name,
                            groupColor = gwa.group.color,
                            nextTriggerTimeMillis = entity.nextTriggerTimeMillis
                        )
                    }
                )
            }
        }

    override fun getAllGroups(): Flow<List<AlarmGroup>> =
        groupDao.getAllGroups().map { groups ->
            groups.map { it.toDomain() }
        }

    override suspend fun getGroupById(id: Long): AlarmGroup? =
        groupDao.getGroupById(id)?.toDomain()

    override suspend fun saveGroup(group: AlarmGroup): Long {
        val entity = GroupEntity(
            id = group.id,
            name = group.name,
            isEnabled = group.isEnabled,
            color = group.color,
            icon = group.icon?.key,
            ringtoneUri = group.ringtoneUri,
            ringtoneName = group.ringtoneName
        )
        return if (group.id == 0L) {
            groupDao.insertGroup(entity)
        } else {
            groupDao.updateGroup(entity)
            group.id
        }
    }

    override suspend fun deleteGroup(group: AlarmGroup) {
        groupDao.deleteGroup(
            GroupEntity(
                id = group.id,
                name = group.name,
                isEnabled = group.isEnabled,
                color = group.color,
                icon = group.icon?.key,
                ringtoneUri = group.ringtoneUri,
                ringtoneName = group.ringtoneName
            )
        )
    }

    override suspend fun toggleGroup(groupId: Long, enabled: Boolean) {
        groupDao.setGroupEnabled(groupId, enabled)
        alarmDao.setAllAlarmsInGroupEnabled(groupId, enabled)
        val alarms = alarmDao.getAlarmsByGroupIdSync(groupId)
        for (alarm in alarms) {
            if (enabled) {
                // A dated alarm whose day has passed stays off instead of ringing on another day.
                if (with(AlarmRepositoryImpl) { alarm.isExpired() }) {
                    alarmDao.setAlarmEnabled(alarm.id, false)
                    continue
                }
                val triggerTime = with(AlarmRepositoryImpl) { alarm.nextTrigger() }
                alarmDao.updateNextTriggerTime(alarm.id, triggerTime)
                alarmScheduler.schedule(
                    Alarm(id = alarm.id, hour = alarm.hour, minute = alarm.minute,
                        isEnabled = true, nextTriggerTimeMillis = triggerTime)
                )
            } else {
                alarmScheduler.cancel(alarm.id)
            }
        }
    }

    private fun GroupEntity.toDomain() = AlarmGroup(
        id = id,
        name = name,
        isEnabled = isEnabled,
        color = color,
        icon = GroupIcon.fromKey(icon),
        ringtoneUri = ringtoneUri,
        ringtoneName = ringtoneName
    )
}
