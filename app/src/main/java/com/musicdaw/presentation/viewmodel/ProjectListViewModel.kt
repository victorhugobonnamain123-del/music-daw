package com.musicdaw.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.musicdaw.domain.model.ProjectSummary
import com.musicdaw.domain.repository.ProjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProjectListViewModel @Inject constructor(
    private val projectRepository: ProjectRepository
) : ViewModel() {

    private val _projects = mutableStateFlow<List<ProjectSummary>>(emptyList())
    val projects: StateFlow<List<ProjectSummary>> = _projects

    private val _isLoading = mutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _error = mutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    init {
        loadProjects()
    }

    private fun loadProjects() {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null

            projectRepository.getAllProjects()
                .catch { e ->
                    _error.value = "Failed to load projects: ${e.message}"
                }
                .collect { projectList ->
                    _projects.value = projectList
                    _isLoading.value = false
                }
        }
    }

    fun createNewProject(name: String = "Untitled Project") {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null

            try {
                val projectId = projectRepository.createProject(name)
                _isLoading.value = false
                // Navigation to editor will be handled by UI
            } catch (e: Exception) {
                _error.value = "Failed to create project: ${e.message}"
                _isLoading.value = false
            }
        }
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch {
            try {
                projectRepository.deleteProject(projectId)
            } catch (e: Exception) {
                _error.value = "Failed to delete project: ${e.message}"
            }
        }
    }
}