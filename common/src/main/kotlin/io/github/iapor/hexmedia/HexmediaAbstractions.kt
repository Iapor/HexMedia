@file:JvmName("HexmediaAbstractions")

package io.github.iapor.hexmedia

import dev.architectury.injectables.annotations.ExpectPlatform
import io.github.iapor.hexmedia.registry.HexmediaRegistrar

fun initRegistries(vararg registries: HexmediaRegistrar<*>) {
    for (registry in registries) {
        initRegistry(registry)
    }
}

@ExpectPlatform
fun <T : Any> initRegistry(registrar: HexmediaRegistrar<T>) {
    throw AssertionError()
}
