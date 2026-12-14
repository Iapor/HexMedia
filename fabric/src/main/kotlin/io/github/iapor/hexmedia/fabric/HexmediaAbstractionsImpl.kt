@file:JvmName("HexmediaAbstractionsImpl")

package io.github.iapor.hexmedia.fabric

import io.github.iapor.hexmedia.registry.HexmediaRegistrar
import net.minecraft.core.Registry

fun <T : Any> initRegistry(registrar: HexmediaRegistrar<T>) {
    val registry = registrar.registry
    registrar.init { id, value -> Registry.register(registry, id, value) }
}
