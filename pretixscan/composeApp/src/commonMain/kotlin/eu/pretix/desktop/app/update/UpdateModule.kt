package eu.pretix.desktop.app.update

import eu.pretix.desktop.cache.Version
import org.koin.dsl.module

internal val updateModule
    get() = module {
        single { UpdateChecker(get(), get(), Version.version, System::currentTimeMillis) }
    }
