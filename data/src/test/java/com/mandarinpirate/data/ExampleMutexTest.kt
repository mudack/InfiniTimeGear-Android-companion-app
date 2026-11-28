package com.mandarinpirate.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.junit.Test


class ExampleMutexTest {

    suspend fun doWork(name: String, mutex: Mutex) {
        println("$name: вызвал функцию")

        mutex.withLock {
            println("$name: 🔒 ВОШЁЛ в критическую секцию")

            repeat(3) { step ->
                println("$name: работа ${step + 1}")
                delay(3000)
            }

            println("$name: 🔓 ВЫШЕЛ из критической секции")
        }
    }

    @Test
    fun main() = runBlocking {
        val mutex = Mutex()

        val jobA = launch(Dispatchers.IO) {
            doWork("A", mutex)
        }

        val jobB = launch(Dispatchers.IO) {
            doWork("B", mutex)
        }

        joinAll(jobA, jobB)

        println("Все операции завершены")
    }
}