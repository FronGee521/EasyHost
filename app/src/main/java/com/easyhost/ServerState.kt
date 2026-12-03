package com.easyhost

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class ActiveSite(val name: String, val port: Int)

/**
 * Состояние серверов. Живёт в процессе: сервис пишет, Activity / виджет / плитка читают.
 * Если процесс убит, состояние сбрасывается вместе с серверами.
 */
object ServerState {
    var sites by mutableStateOf<List<ActiveSite>>(emptyList())
        internal set

    /** Активные LAN-клиенты; пишет ClientRegistry, читают UI/виджет. */
    var clients by mutableStateOf<List<ActiveClient>>(emptyList())
        internal set

    /** Время автостопа (мс, unixtime) или 0, если таймер не задан. */
    var stopAt by mutableLongStateOf(0L)
        internal set

    /** Последняя ошибка запуска; Activity показывает её и обнуляет. */
    var error by mutableStateOf<String?>(null)
}
