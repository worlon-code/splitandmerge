package com.splitandmerge.mkvslice.domain.rename

sealed interface RenameOutcome {
    /** [newUri] is the file's address after the rename, when the storage gave it another one. */
    data class Success(val actualName: String, val newUri: String? = null) : RenameOutcome
    data class Failure(val errorMessage: String, val isPermissionError: Boolean = false) : RenameOutcome
}

interface DocumentRenamer {
    fun rename(uri: String, newName: String): RenameOutcome
    fun supportsRename(uri: String): Boolean
}
