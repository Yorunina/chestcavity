const ccSource = 'kubejs:dead_undead'
const ccTarget = 'kubejs:reborn_undead'
const ccMap = [1, 2, 3, 4, 5, 7, 8, 9, 10, 11, 12, 13, 15, 16, 17]

ServerEvents.highPriorityData(event => {
    function add(name, config) {
        config.type = 'chestcavity:init_chest_cavity'
        event.addJson('cctest:powers/' + name, config)
        event.addJson('cctest:origins/' + name, { powers: ['cctest:' + name], icon: { item: 'minecraft:bone' } })
    }
    function attempt(name, target, props) {
        let config = { mode: 'expand', from_inventory_type: ccSource, inventory_type: target }
        Object.keys(props).forEach(key => { config[key] = props[key] })
        add(name, config)
    }
    attempt('identity', ccTarget, {})
    attempt('wrong', ccSource, { from_inventory_type: ccTarget })
    attempt('missing', 'cctest:unknown', {})
    attempt('short', ccTarget, { slot_map: [1, 2] })
    attempt('collision', ccTarget, { slot_map: ccMap.slice(0, 14).concat([1]) })
    attempt('overflow', ccTarget, { slot_map: ccMap.slice(0, 14).concat([19]) })
    attempt('no_room', ccTarget, { mode: 'merge', changes: [
        { slot: 15, item: 'minecraft:bone', only_empty: true },
        { slot: 0, item: 'minecraft:coal', replace_if: 'minecraft:stone' },
        { slot: 1, item: 'minecraft:coal', replace_if: 'minecraft:iron_sword' }
    ] })
    attempt('bad_change', ccTarget, { mode: 'merge', changes: [
        { slot: 0, item: 'minecraft:coal', replace_if: 'minecraft:stone' },
        { slot: 19, item: 'minecraft:coal', only_empty: true }
    ] })
    add('shrink', { mode: 'expand', from_inventory_type: ccTarget, inventory_type: ccSource })
    add('start', { inventory_type: ccSource, organs: [{ slot: 8, item: 'minecraft:bone' }] })
    add('grow', { mode: 'expand', from_inventory_type: ccSource, inventory_type: ccTarget, slot_map: ccMap })
    add('merge', { mode: 'merge', from_inventory_type: ccTarget, inventory_type: ccTarget, changes: [
        { slot: 0, item: 'minecraft:gold_ingot', only_empty: true },
        { slot: 1, item: 'minecraft:coal', only_empty: true },
        { slot: 2, item: 'minecraft:emerald', replace_if: 'minecraft:iron_sword' },
        { slot: 3, item: 'minecraft:emerald', replace_if: '#minecraft:planks' },
        { slot: 4, item: 'minecraft:coal', replace_if: 'minecraft:iron_sword' },
        { slot: 5, item: 'minecraft:coal', replace_if: 'minecraft:bone' }
    ] })
})

ServerEvents.loaded(event => {
    const Fake = Java.loadClass('net.minecraftforge.common.util.FakePlayerFactory')
    const Origins = Java.loadClass('io.github.edwinmindcraft.origins.api.OriginsAPI')
    const Container = Java.loadClass('io.github.edwinmindcraft.origins.api.capabilities.IOriginContainer')
    const RL = Java.loadClass('net.minecraft.resources.ResourceLocation')
    const player = Fake.getMinecraft(event.server.overworld())
    const origins = Container.get(player).orElse(null)
    const layer = Origins.getLayersRegistry(event.server).get(new RL('origins:origin'))
    const cc = player.getChestCavityInstance()
    function pick(name) {
        const origin = Origins.getOriginsRegistry(event.server).get(new RL('cctest:' + name))
        if (!origin) throw new Error('missing origin ' + name)
        origins.setOrigin(layer, origin)
    }
    function check(ok, label) {
        if (!ok) throw new Error('CC-FAIL ' + label)
        console.info('CC-PASS ' + label)
    }
    pick('start')
    check(String(cc.inventoryType) === ccSource && cc.inventory.getItem(8).id === 'minecraft:bone', 'legacy')
    const bag = player.getInventory()
    bag.clearContent()
    cc.inventory.setItem(0, Item.of('minecraft:stone', 7))
    cc.inventory.setItem(1, Item.of('minecraft:iron_sword', '{Damage:17,probe:{serial:41}}'))
    cc.inventory.setItem(2, Item.of('minecraft:oak_planks', 4))
    cc.inventory.setItem(3, Item.of('minecraft:diamond'))
    cc.inventory.setItem(4, Item.of('minecraft:bone', '{cannotRemove:1b}'))
    cc.inventory.setItem(14, Item.of('minecraft:apple', 3))
    function item(i) { return cc.inventory.getItem(i) }
    const power = Java.loadClass('net.tigereye.chestcavity.compat.origins.InitChestCavityPower')
    function can(name) { return power.canMigrate(player, new RL('cctest:' + name)) }
    function reject(name) {
        const before = cc.inventory.createTag().toString()
        const layout = String(cc.inventoryType)
        check(!can(name), name + '-preflight')
        pick(name)
        check(String(cc.inventoryType) === layout && cc.inventory.createTag().toString() === before, name + '-unchanged')
    }
    check(can('grow') && !can('start') && !can('unknown') && String(cc.inventoryType) === ccSource, 'preflight')
    ;['wrong', 'missing', 'short', 'collision', 'overflow', 'bad_change'].forEach(reject)
    check(bag.isEmpty(), 'reject-no-refund')
    for (let i = 0; i < 35; i++) bag.setItem(i, Item.of('minecraft:stone'))
    reject('no_room')
    check(bag.getItem(35).isEmpty() && can('grow'), 'not-enough-room-no-partial-refund')
    bag.clearContent()
    pick('grow')
    check(String(cc.inventoryType) === ccTarget && cc.inventory.getItem(10).id === 'minecraft:bone', 'expand-mapped')
    check(cc.inventory.getContainerSize() === 19 && item(17).count === 3 && bag.isEmpty(), 'end-slot-no-box')
    check(item(2).damageValue === 17 && item(2).nbt.probe.serial === 41, 'moved-nbt')
    pick('merge')
    check(item(0).id === 'minecraft:gold_ingot' && item(1).count === 7, 'fill-empty-only')
    check(item(2).id === 'minecraft:emerald' && item(3).id === 'minecraft:emerald', 'match-item-tag')
    check(item(4).id === 'minecraft:diamond' && item(5).id === 'minecraft:bone', 'unmatched-locked')
    check(bag.getItem(0).id === 'minecraft:iron_sword' && bag.getItem(0).nbt.probe.serial === 41 &&
        bag.getItem(0).damageValue === 17 && bag.getItem(1).count === 4 && bag.getItem(2).isEmpty(), 'originals-returned')
    cc.inventory.setItem(0, Item.empty)
    pick('merge')
    check(item(0).isEmpty() && bag.getItem(2).isEmpty(), 'same-origin-not-replayed')
    reject('shrink')
    pick('start')
    check(bag.getItem(2).id === 'chestcavity:surgical_box' && bag.getItem(2).nbt.InventoryType === ccTarget, 'legacy-box')
    bag.clearContent()
    for (let i = 0; i < 15; i++) cc.inventory.setItem(i, Item.of('minecraft:stone', i + 1))
    for (let i = 0; i < 36; i++) bag.setItem(i, Item.of('minecraft:apple'))
    pick('identity')
    let exact = cc.inventory.getContainerSize() === 19 && cc.inventory.countEmpty() === 4
    for (let i = 0; i < 15; i++) exact = exact && item(i).count === i + 1
    check(exact && String(cc.inventoryType) === ccTarget, 'full-inventory-same-indices')
    const Tag = Java.loadClass('net.minecraft.nbt.CompoundTag')
    const saved = new Tag()
    cc.toTag(saved, player)
    const beforeLoad = cc.inventory.createTag().toString()
    cc.inventory.setItem(14, Item.empty)
    cc.fromTag(saved, player)
    check(String(cc.inventoryType) === ccTarget && cc.inventory.createTag().toString() === beforeLoad, 'save-load')
    console.info('CC-DONE')
})
