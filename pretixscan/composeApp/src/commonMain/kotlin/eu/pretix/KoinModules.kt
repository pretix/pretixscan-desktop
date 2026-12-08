package eu.pretix

import di.platformModules
import eu.pretix.desktop.app.sync.syncModule
import eu.pretix.desktop.app.update.updateModule
import eu.pretix.desktop.cache.di.cacheModules
import eu.pretix.desktop.migration.di.migrationModule
import eu.pretix.desktop.webcam.webCamModule
import eu.pretix.scan.main.mainModule
import eu.pretix.scan.settings.settingsModule
import eu.pretix.scan.setup.setupModule
import eu.pretix.scan.status.statusModule
import eu.pretix.scan.tickets.ticketsModule
import org.koin.core.KoinApplication

fun KoinApplication.initModules() {
    modules(platformModules)
    modules(cacheModules)
    modules(migrationModule)
    modules(pretixModules)
    modules(ticketsModule)
    modules(syncModule)
    modules(updateModule)
    modules(setupModule)
    modules(mainModule)
    modules(webCamModule)
    modules(settingsModule)
    modules(statusModule)
}