package com.example.domain.usecase

import com.example.domain.model.SystemHealthStatus
import com.example.util.PermissionHealthChecker

class CheckSystemHealthUseCase(
    private val permissionHealthChecker: PermissionHealthChecker
) {
    operator fun invoke(): SystemHealthStatus = permissionHealthChecker.evaluate()
}
