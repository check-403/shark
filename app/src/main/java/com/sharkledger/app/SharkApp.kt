package com.sharkledger.app

import android.app.Application
import com.sharkledger.app.data.Repo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class SharkApp : Application() {
    val repo: Repo by lazy { Repo(this) }

    /** 应用级后台作用域：退到后台后仍能完成自动备份。 */
    val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}
