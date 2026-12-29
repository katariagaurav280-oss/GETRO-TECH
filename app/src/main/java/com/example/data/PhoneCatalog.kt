package com.example.data

enum class StudioSection(val label: String) {
    HARDWARE("Hardware"),
    DISPLAY("Display Side"),
    INNERWARE("Inner-ware")
}

enum class InnerComponent(val label: String, val code: String, val summary: String) {
    MOTHERBOARD("Motherboard", "PCB", "Logic board substrate & trace routing"),
    PROCESSOR("Processor", "SOC", "Compute cluster, NPU & GPU die"),
    RAM("RAM", "MEM", "High-bandwidth volatile memory stack"),
    STORAGE("Storage", "NVM", "Flash array & controller bus"),
    BATTERY("Battery", "BAT", "Cell chemistry & charge controller"),
    CAMERAS("Cameras", "CAM", "Sensor array, optics & OIS ring"),
    COOLING("Cooling", "THM", "Heat dissipation & vapor chamber"),
    SPEAKERS("Speakers", "SPK", "Acoustic chamber & dual drivers"),
    SENSORS("Sensors", "SNS", "LiDAR, IR, barometer & biometrics"),
    CONNECTORS("Connectors", "I/O", "USB bus, MagDock & pogo pins")
}

object PhoneCatalog {
    // Hardware options
    val chassisMaterials = listOf(
        "Titanium Grade 5",
        "Recycled Aluminum",
        "Forged Carbon",
        "Clear Polycarbonate"
    )
    val frameEdges = listOf("Flat Machined", "Micro-Curved", "Chamfered Rail", "Bumper Grip")
    val colorways = listOf("Obsidian Cyan", "Arctic Silver", "Cobalt Pulse", "Stealth Carbon")
    val glyphPatterns = listOf("Tri-Segment Pulse", "Minimal Arc", "Matrix Dot Strip", "Stealth Off")

    // Display options
    val displayPanels = listOf("LTPO AMOLED", "Flat OLED", "Micro-LED Pro", "Matte LCD Lab")
    val displaySizes = listOf("6.1 in", "6.4 in", "6.7 in", "6.9 in")
    val refreshRates = listOf("60 Hz", "90 Hz", "120 Hz", "144 Hz")
    val bezelStyles = listOf("Ultra-Slim 1.1mm", "Symmetrical 1.8mm", "Rugged 3.0mm")
    val cutoutStyles = listOf("Punch-Hole", "Pill Island", "Under-Display", "Tear-Drop")

    // 10 Inner-ware options
    fun optionsFor(component: InnerComponent): List<String> = when (component) {
        InnerComponent.MOTHERBOARD -> listOf(
            "Cobalt Dual-Layer PCB",
            "Matte Black HDI",
            "Gold-Trace Rigid-Flex",
            "Cyan Grid Modular"
        )
        InnerComponent.PROCESSOR -> listOf(
            "Getro Neural X1",
            "Snap-Core 8 Lab",
            "Custom RISC-V Dev",
            "Efficiency Lite M4"
        )
        InnerComponent.RAM -> listOf(
            "8GB LPDDR5",
            "12GB LPDDR5X",
            "16GB LPDDR5X",
            "24GB LPDDR5T"
        )
        InnerComponent.STORAGE -> listOf(
            "128GB UFS 3.1",
            "256GB UFS 4.0",
            "512GB UFS 4.0",
            "1TB NVMe Micro"
        )
        InnerComponent.BATTERY -> listOf(
            "4200mAh Li-Po",
            "5000mAh Dual-Cell",
            "5500mAh Si-Carbon",
            "6000mAh Solid-State"
        )
        InnerComponent.CAMERAS -> listOf(
            "Dual 50MP Minimal",
            "Triple 50MP Ring",
            "Periscope Quad 200MP",
            "Single Pro 1-inch"
        )
        InnerComponent.COOLING -> listOf(
            "Graphite Sheet",
            "Dual Copper Pipes",
            "Vapor Chamber Pro",
            "Active Micro-Fan"
        )
        InnerComponent.SPEAKERS -> listOf(
            "Dual Stereo Cavity",
            "Quad Spatial Array",
            "Bass Chamber Boost",
            "Studio Front-Firing"
        )
        InnerComponent.SENSORS -> listOf(
            "Gyro + Ultrasonic FP",
            "LiDAR + Thermal IR",
            "Barometer + Spectral",
            "Full Lab Sensor Rig"
        )
        InnerComponent.CONNECTORS -> listOf(
            "USB-C 3.2 + MagDock",
            "USB-C + 3.5mm Jack",
            "Dual USB-C Lab Bus",
            "Modular Pogo + USB4"
        )
    }

    fun selectedValue(design: PhoneDesign, component: InnerComponent): String = when (component) {
        InnerComponent.MOTHERBOARD -> design.motherboard
        InnerComponent.PROCESSOR -> design.processor
        InnerComponent.RAM -> design.ram
        InnerComponent.STORAGE -> design.storage
        InnerComponent.BATTERY -> design.battery
        InnerComponent.CAMERAS -> design.cameras
        InnerComponent.COOLING -> design.cooling
        InnerComponent.SPEAKERS -> design.speakers
        InnerComponent.SENSORS -> design.sensors
        InnerComponent.CONNECTORS -> design.connectors
    }

    fun withComponent(design: PhoneDesign, component: InnerComponent, value: String): PhoneDesign =
        when (component) {
            InnerComponent.MOTHERBOARD -> design.copy(motherboard = value)
            InnerComponent.PROCESSOR -> design.copy(processor = value)
            InnerComponent.RAM -> design.copy(ram = value)
            InnerComponent.STORAGE -> design.copy(storage = value)
            InnerComponent.BATTERY -> design.copy(battery = value)
            InnerComponent.CAMERAS -> design.copy(cameras = value)
            InnerComponent.COOLING -> design.copy(cooling = value)
            InnerComponent.SPEAKERS -> design.copy(speakers = value)
            InnerComponent.SENSORS -> design.copy(sensors = value)
            InnerComponent.CONNECTORS -> design.copy(connectors = value)
        }.let(::recalculateMetrics)

    fun recalculateMetrics(design: PhoneDesign): PhoneDesign {
        var weight = 148
        var cost = 220
        var thermal = 62

        weight += when {
            design.chassisMaterial.contains("Titanium") -> 22
            design.chassisMaterial.contains("Aluminum") -> 14
            design.chassisMaterial.contains("Carbon") -> 6
            else -> 10
        }
        cost += when {
            design.chassisMaterial.contains("Titanium") -> 55
            design.chassisMaterial.contains("Carbon") -> 40
            design.chassisMaterial.contains("Aluminum") -> 25
            else -> 15
        }
        weight += when {
            design.displaySize.startsWith("6.9") -> 16
            design.displaySize.startsWith("6.7") -> 10
            design.displaySize.startsWith("6.4") -> 4
            else -> 0
        }
        cost += when {
            design.displayPanel.contains("Micro-LED") -> 140
            design.displayPanel.contains("LTPO") -> 85
            design.displayPanel.contains("OLED") -> 55
            else -> 30
        }
        cost += when {
            design.ram.startsWith("24GB") -> 95
            design.ram.startsWith("16GB") -> 60
            design.ram.startsWith("12GB") -> 40
            else -> 25
        }
        cost += when {
            design.storage.startsWith("1TB") -> 120
            design.storage.startsWith("512GB") -> 75
            design.storage.startsWith("256GB") -> 45
            else -> 25
        }
        weight += when {
            design.battery.startsWith("6000") -> 19
            design.battery.startsWith("5500") -> 13
            design.battery.startsWith("5000") -> 8
            else -> 2
        }
        cost += when {
            design.battery.contains("Solid-State") -> 75
            design.battery.contains("Si-Carbon") -> 42
            else -> 22
        }
        cost += when {
            design.cameras.contains("Quad") -> 135
            design.cameras.contains("Triple") -> 85
            design.cameras.contains("1-inch") -> 110
            else -> 48
        }
        thermal += when {
            design.cooling.contains("Micro-Fan") -> 32
            design.cooling.contains("Vapor Chamber") -> 24
            design.cooling.contains("Copper") -> 15
            else -> 5
        }
        if (design.motherboard.contains("Gold-Trace") || design.motherboard.contains("Cyan Grid")) {
            thermal += 5
            cost += 30
        }
        if (design.chassisMaterial.contains("Titanium")) thermal += 3
        if (design.processor.contains("RISC-V")) cost += 35

        return design.copy(
            estimatedWeightG = weight.coerceIn(120, 320).toLong(),
            estimatedCostUsd = cost.coerceIn(250, 2200).toLong(),
            thermalScore = thermal.coerceIn(40, 99).toLong()
        )
    }

    fun toAiSummary(design: PhoneDesign): String = buildString {
        appendLine("Prototype Name: ${design.name}")
        appendLine("Hardware: ${design.chassisMaterial}, ${design.frameEdge}, ${design.colorway}, Glyph=${design.glyphPattern}")
        appendLine("Display: ${design.displaySize} ${design.displayPanel} @ ${design.refreshRate}, ${design.bezelStyle}, ${design.cutoutStyle}")
        appendLine("Inner-ware:")
        InnerComponent.entries.forEach { comp ->
            appendLine("- ${comp.label}: ${selectedValue(design, comp)}")
        }
        appendLine("Targets: ~${design.estimatedWeightG}g | Thermal Score ${design.thermalScore}/100 | Est. BOM $${design.estimatedCostUsd}")
    }
}
