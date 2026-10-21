package com.sharkledger.app

import android.app.Application
import com.sharkledger.app.data.Repo

class SharkApp : Application() {
    val repo: Repo by lazy { Repo(this) }
}
