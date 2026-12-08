package eu.pretix.desktop.app.update

data class UpdateCheck(
    val checkedAt: Long,
    val checkedVersion: String,
    val availableVersion: String?
)
