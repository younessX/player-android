/*****************************************************************************
 * AppExecutors.kt
 *
 * Copyright © 2024 VLC authors and VideoLAN
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston MA 02110-1301, USA.
 */

package org.videolan.vlc.gui.moflex.utils

import android.os.Handler
import android.os.Looper
import java.util.concurrent.*

/**
 * Thread pool executor manager for background tasks
 * Provides separate executors for disk I/O, network operations, and ad loading
 */
object AppExecutors {

    // Thread pools for different types of operations
    private val diskIO: ExecutorService = Executors.newSingleThreadExecutor()
    private val networkIO: ScheduledExecutorService = Executors.newScheduledThreadPool(16)
    private val adsIO: ExecutorService = Executors.newSingleThreadExecutor()

    // Task tracker
    private val networkTasks: ConcurrentMap<String, Future<*>> = ConcurrentHashMap()
    private val adsTasks: ConcurrentMap<String, Future<*>> = ConcurrentHashMap()

    private const val SCHEDULED_TASKS_TIMEOUT = 3000L

    fun diskIO(): ExecutorService = diskIO

    fun getNetworkIO(): ScheduledExecutorService = networkIO

    fun networkIoShutdown() {
        networkIO.shutdown()
    }

    fun getAdsIO(): ExecutorService = adsIO

    /**
     * Submit a network task with default timeout
     */
    fun submitNetworkTask(taskId: String, task: Runnable): Future<*> {
        return submitNetworkTask(taskId, task, SCHEDULED_TASKS_TIMEOUT)
    }

    /**
     * Submit a network task with custom timeout
     */
    fun submitNetworkTask(taskId: String, task: Runnable, timeout: Long): Future<*> {
        val future = networkIO.submit(TrackedRunnable(task) { removeNetworkTask(taskId) })
        networkTasks[taskId] = future

        // Schedule cleanup after timeout
        networkIO.schedule({
            networkTasks[taskId]?.let { runningTask ->
                if (!runningTask.isDone) {
                    runningTask.cancel(true)
                    removeNetworkTask(taskId)
                }
            }
        }, timeout, TimeUnit.MILLISECONDS)

        return future
    }

    /**
     * Submit an ads-related task
     */
    fun submitAdsTask(taskId: String, task: Runnable): Future<*> {
        val future = adsIO.submit(TrackedRunnable(task) { removeAdsTask(taskId) })
        adsTasks[taskId] = future
        return future
    }

    private fun removeNetworkTask(taskId: String) {
        networkTasks[taskId]?.let { task ->
            task.cancel(true)
            networkTasks.remove(taskId)
        }
    }

    private fun removeAdsTask(taskId: String) {
        adsTasks[taskId]?.let { task ->
            task.cancel(true)
            adsTasks.remove(taskId)
        }
    }

    /**
     * Runnable wrapper that tracks task completion
     */
    private class TrackedRunnable(
        private val task: Runnable,
        private val onComplete: Runnable
    ) : Runnable {
        override fun run() {
            try {
                task.run()
            } finally {
                onComplete.run()
            }
        }
    }

    /**
     * Executor that runs tasks on the main thread
     */
    class MainThreadExecutor : Executor {
        private val mainThreadHandler = Handler(Looper.getMainLooper())

        override fun execute(command: Runnable) {
            mainThreadHandler.post(command)
        }
    }
}
