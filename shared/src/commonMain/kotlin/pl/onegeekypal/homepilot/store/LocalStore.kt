package pl.onegeekypal.homepilot.store

import kotlinx.io.files.Path

//interface LocalStore {
//    suspend fun putString(key: String, value: String)
//    suspend fun getString(key: String): String?
//    fun observeString(key: String): Flow<String?>
//}

expect var files: Path?
expect var cache: Path?


//expect fun createFileLocalStore(dirPath: String, fileName: String = "localstore.json"): LocalStore
