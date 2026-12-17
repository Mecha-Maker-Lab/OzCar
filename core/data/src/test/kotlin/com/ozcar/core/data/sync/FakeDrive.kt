package com.ozcar.core.data.sync

// Drive وهمي في الذاكرة يحاكي الأعطال: انقطاع، امتلاء، سحب إذن
class FakeDrive : DriveApi {
    val files = linkedMapOf<String, Pair<String, ByteArray>>()
    var failWith: DriveException.Kind? = null
    var failUploadWith: DriveException.Kind? = null
    private var n = 0

    private fun check() = failWith?.let { throw DriveException(it) }

    override suspend fun list(): List<RemoteFile> {
        check()
        return files.map { (id, v) -> RemoteFile(id, v.first) }
    }
    override suspend fun download(id: String): ByteArray {
        check()
        return files.getValue(id).second
    }
    override suspend fun upload(name: String, bytes: ByteArray): RemoteFile {
        check()
        failUploadWith?.let { throw DriveException(it) }
        val id = "f${++n}"
        files[id] = name to bytes
        return RemoteFile(id, name)
    }
    override suspend fun delete(id: String) {
        check()
        files.remove(id)
    }
}
