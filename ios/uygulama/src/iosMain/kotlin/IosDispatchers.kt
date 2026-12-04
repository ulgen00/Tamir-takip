package com.cepatolyesi.app

import kotlinx.coroutines.IO

/** iPhone'da Dispatchers.IO ayrı bir uzantı; Android kaynaklarındaki Dispatchers.IO buna yönlenir (build.gradle.kts) */
object IosDispatchers { val IO = kotlinx.coroutines.Dispatchers.IO }
