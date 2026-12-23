// SPDX-License-Identifier: LicenseRef-Mocha-1.0
package com.mocharealm.bell.ui.utils

import androidx.compose.runtime.Composable
import com.mocharealm.bell.domain.model.MusicError
import com.mocharealm.bell.domain.model.MusicErrorKind
import com.mocharealm.bell.resources.Res
import com.mocharealm.bell.resources.error_connection
import com.mocharealm.bell.resources.error_delete_forbidden
import com.mocharealm.bell.resources.error_device_audio_permission
import com.mocharealm.bell.resources.error_empty_station
import com.mocharealm.bell.resources.error_invalid_argument
import com.mocharealm.bell.resources.error_invalid_server
import com.mocharealm.bell.resources.error_missing_artist
import com.mocharealm.bell.resources.error_playlist_name
import com.mocharealm.bell.resources.error_request
import com.mocharealm.bell.resources.error_server_scheme
import com.mocharealm.bell.resources.error_storage_insufficient
import com.mocharealm.bell.resources.error_timeout
import com.mocharealm.bell.resources.error_unauthorized
import org.jetbrains.compose.resources.stringResource

@Composable
fun MusicError.displayText(): String =
    when (kind) {
        MusicErrorKind.Unauthorized -> stringResource(Res.string.error_unauthorized)
        MusicErrorKind.Request ->
            status?.let { stringResource(Res.string.error_request, it) }
                ?: stringResource(Res.string.error_connection)
        MusicErrorKind.Timeout -> stringResource(Res.string.error_timeout)
        MusicErrorKind.InvalidArgument -> stringResource(Res.string.error_invalid_argument)
        MusicErrorKind.Connection -> stringResource(Res.string.error_connection)
        MusicErrorKind.InvalidServerScheme -> stringResource(Res.string.error_server_scheme)
        MusicErrorKind.InvalidServer -> stringResource(Res.string.error_invalid_server)
        MusicErrorKind.EmptyStation -> stringResource(Res.string.error_empty_station)
        MusicErrorKind.MissingArtist -> stringResource(Res.string.error_missing_artist)
        MusicErrorKind.PlaylistNameRequired -> stringResource(Res.string.error_playlist_name)
        MusicErrorKind.DeleteForbidden -> stringResource(Res.string.error_delete_forbidden)
        MusicErrorKind.InsufficientStorage -> stringResource(Res.string.error_storage_insufficient)
        MusicErrorKind.DevicePermissionRequired ->
            stringResource(Res.string.error_device_audio_permission)
    }
