@file:JvmName("HexmediaAbstractionsImpl")

package io.github.iapor.hexmedia.forge

import io.github.iapor.hexmedia.registry.HexmediaRegistrar
import net.minecraftforge.registries.RegisterEvent
import thedarkcolour.kotlinforforge.forge.MOD_BUS

fun <T : Any> initRegistry(registrar: HexmediaRegistrar<T>) {
    MOD_BUS.addListener { event: RegisterEvent ->
        event.register(registrar.registryKey) { helper ->
            registrar.init(helper::register)
        }
    }
}
