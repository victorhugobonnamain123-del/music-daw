package com.musicdaw.domain.repository

import com.musicdaw.domain.model.Project
import com.musicdaw.domain.model.ProjectSummary
import com.musicdaw.domain.model.Track
import kotlinx.coroutines.flow.Flow

interface ProjectRepository {
    fun getAllProjects(): Flow<List<ProjectSummary>>
    suspend fun getProjectById(id: Long): Project?
    suspend fun getProjectWithTracks(id: Long): Project?
    suspend fun createProject(name: String): Long
    suspend fun saveProject(project: Project): Long
    suspend fun deleteProject(id: Long)

    suspend fun addTrack(projectId: Long, track: Track): Long
    suspend fun updateTrack(track: Track)
    suspend fun deleteTrack(trackId: Long)
    suspend fun reorderTracks(projectId: Long, fromIndex: Int, toIndex: Int)

    fun getAudioFilePath(projectId: Long, trackId: Long): java.io.File
}