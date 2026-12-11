package com.example

import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun buildConfig_ownerEmailIsConfigured() {
    assertEquals("student1122567@gmail.com", BuildConfig.OWNER_EMAIL)
  }
}
