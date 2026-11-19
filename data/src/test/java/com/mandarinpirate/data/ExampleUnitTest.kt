package com.mandarinpirate.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }


//    @Test
//    fun `disconnect during read terminates pending operation`() = runTest {
//        val fakeGatt = FakeGattTransport()
//        val controller = createController(fakeGatt, backgroundScope)
//
//        controller.connect(TEST_DEVICE)
//        fakeGatt.simulateConnected()
//
//        val read = async {
//            controller.readCharacteristic(
//                BATTERY_SERVICE_UUID,
//                BATTERY_LEVEL_UUID
//            )
//        }
//
//        runCurrent()
//
//        fakeGatt.simulateDisconnected()
//        runCurrent()
//
//        assertTrue(read.isCompleted)
//        assertTrue(read.getCompletionExceptionOrNull() != null)
//    }

}