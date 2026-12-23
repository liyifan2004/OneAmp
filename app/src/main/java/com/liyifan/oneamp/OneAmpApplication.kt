// [INPUT]: 依赖 Application 与 TileRefresh
// [OUTPUT]: 提供 OneAmpApplication：进程启动时调用 TileRefresh.install 把磁贴刷新挂到 BoostState.onChanged
// [POS]: app 进程入口（AndroidManifest 的 application.android:name 指向它）。不持有业务状态，只做一次性挂点安装。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp

import android.app.Application
import com.liyifan.oneamp.tile.TileRefresh

class OneAmpApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        TileRefresh.install(this)
    }
}
