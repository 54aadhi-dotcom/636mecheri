package com.mecheri636.offline.ui.catalog

import androidx.annotation.DrawableRes
import com.mecheri636.offline.R

// Static compile-time icon map so R8 shrinkResources never strips the 245 vector drawables.
object ProductIconMap {

    @DrawableRes
    fun drawableFor(productId: Int): Int = when (productId) {
        1 -> R.drawable.ic_prod_001
        2 -> R.drawable.ic_prod_002
        3 -> R.drawable.ic_prod_003
        4 -> R.drawable.ic_prod_004
        5 -> R.drawable.ic_prod_005
        6 -> R.drawable.ic_prod_006
        7 -> R.drawable.ic_prod_007
        8 -> R.drawable.ic_prod_008
        9 -> R.drawable.ic_prod_009
        10 -> R.drawable.ic_prod_010
        11 -> R.drawable.ic_prod_011
        12 -> R.drawable.ic_prod_012
        13 -> R.drawable.ic_prod_013
        14 -> R.drawable.ic_prod_014
        15 -> R.drawable.ic_prod_015
        16 -> R.drawable.ic_prod_016
        17 -> R.drawable.ic_prod_017
        18 -> R.drawable.ic_prod_018
        19 -> R.drawable.ic_prod_019
        20 -> R.drawable.ic_prod_020
        21 -> R.drawable.ic_prod_021
        22 -> R.drawable.ic_prod_022
        23 -> R.drawable.ic_prod_023
        24 -> R.drawable.ic_prod_024
        25 -> R.drawable.ic_prod_025
        26 -> R.drawable.ic_prod_026
        27 -> R.drawable.ic_prod_027
        28 -> R.drawable.ic_prod_028
        29 -> R.drawable.ic_prod_029
        30 -> R.drawable.ic_prod_030
        31 -> R.drawable.ic_prod_031
        32 -> R.drawable.ic_prod_032
        33 -> R.drawable.ic_prod_033
        34 -> R.drawable.ic_prod_034
        35 -> R.drawable.ic_prod_035
        36 -> R.drawable.ic_prod_036
        37 -> R.drawable.ic_prod_037
        38 -> R.drawable.ic_prod_038
        39 -> R.drawable.ic_prod_039
        40 -> R.drawable.ic_prod_040
        41 -> R.drawable.ic_prod_041
        42 -> R.drawable.ic_prod_042
        43 -> R.drawable.ic_prod_043
        44 -> R.drawable.ic_prod_044
        45 -> R.drawable.ic_prod_045
        46 -> R.drawable.ic_prod_046
        47 -> R.drawable.ic_prod_047
        48 -> R.drawable.ic_prod_048
        49 -> R.drawable.ic_prod_049
        50 -> R.drawable.ic_prod_050
        51 -> R.drawable.ic_prod_051
        52 -> R.drawable.ic_prod_052
        53 -> R.drawable.ic_prod_053
        54 -> R.drawable.ic_prod_054
        55 -> R.drawable.ic_prod_055
        56 -> R.drawable.ic_prod_056
        57 -> R.drawable.ic_prod_057
        58 -> R.drawable.ic_prod_058
        59 -> R.drawable.ic_prod_059
        60 -> R.drawable.ic_prod_060
        61 -> R.drawable.ic_prod_061
        62 -> R.drawable.ic_prod_062
        63 -> R.drawable.ic_prod_063
        64 -> R.drawable.ic_prod_064
        65 -> R.drawable.ic_prod_065
        66 -> R.drawable.ic_prod_066
        67 -> R.drawable.ic_prod_067
        68 -> R.drawable.ic_prod_068
        69 -> R.drawable.ic_prod_069
        70 -> R.drawable.ic_prod_070
        71 -> R.drawable.ic_prod_071
        72 -> R.drawable.ic_prod_072
        73 -> R.drawable.ic_prod_073
        74 -> R.drawable.ic_prod_074
        75 -> R.drawable.ic_prod_075
        76 -> R.drawable.ic_prod_076
        77 -> R.drawable.ic_prod_077
        78 -> R.drawable.ic_prod_078
        79 -> R.drawable.ic_prod_079
        80 -> R.drawable.ic_prod_080
        81 -> R.drawable.ic_prod_081
        82 -> R.drawable.ic_prod_082
        83 -> R.drawable.ic_prod_083
        84 -> R.drawable.ic_prod_084
        85 -> R.drawable.ic_prod_085
        86 -> R.drawable.ic_prod_086
        87 -> R.drawable.ic_prod_087
        88 -> R.drawable.ic_prod_088
        89 -> R.drawable.ic_prod_089
        90 -> R.drawable.ic_prod_090
        91 -> R.drawable.ic_prod_091
        92 -> R.drawable.ic_prod_092
        93 -> R.drawable.ic_prod_093
        94 -> R.drawable.ic_prod_094
        95 -> R.drawable.ic_prod_095
        96 -> R.drawable.ic_prod_096
        97 -> R.drawable.ic_prod_097
        98 -> R.drawable.ic_prod_098
        99 -> R.drawable.ic_prod_099
        100 -> R.drawable.ic_prod_100
        101 -> R.drawable.ic_prod_101
        102 -> R.drawable.ic_prod_102
        103 -> R.drawable.ic_prod_103
        104 -> R.drawable.ic_prod_104
        105 -> R.drawable.ic_prod_105
        106 -> R.drawable.ic_prod_106
        107 -> R.drawable.ic_prod_107
        108 -> R.drawable.ic_prod_108
        109 -> R.drawable.ic_prod_109
        110 -> R.drawable.ic_prod_110
        111 -> R.drawable.ic_prod_111
        112 -> R.drawable.ic_prod_112
        113 -> R.drawable.ic_prod_113
        114 -> R.drawable.ic_prod_114
        115 -> R.drawable.ic_prod_115
        116 -> R.drawable.ic_prod_116
        117 -> R.drawable.ic_prod_117
        118 -> R.drawable.ic_prod_118
        119 -> R.drawable.ic_prod_119
        120 -> R.drawable.ic_prod_120
        121 -> R.drawable.ic_prod_121
        122 -> R.drawable.ic_prod_122
        123 -> R.drawable.ic_prod_123
        124 -> R.drawable.ic_prod_124
        125 -> R.drawable.ic_prod_125
        126 -> R.drawable.ic_prod_126
        127 -> R.drawable.ic_prod_127
        128 -> R.drawable.ic_prod_128
        129 -> R.drawable.ic_prod_129
        130 -> R.drawable.ic_prod_130
        131 -> R.drawable.ic_prod_131
        132 -> R.drawable.ic_prod_132
        133 -> R.drawable.ic_prod_133
        134 -> R.drawable.ic_prod_134
        135 -> R.drawable.ic_prod_135
        136 -> R.drawable.ic_prod_136
        137 -> R.drawable.ic_prod_137
        138 -> R.drawable.ic_prod_138
        139 -> R.drawable.ic_prod_139
        140 -> R.drawable.ic_prod_140
        141 -> R.drawable.ic_prod_141
        142 -> R.drawable.ic_prod_142
        143 -> R.drawable.ic_prod_143
        144 -> R.drawable.ic_prod_144
        145 -> R.drawable.ic_prod_145
        146 -> R.drawable.ic_prod_146
        147 -> R.drawable.ic_prod_147
        148 -> R.drawable.ic_prod_148
        149 -> R.drawable.ic_prod_149
        150 -> R.drawable.ic_prod_150
        151 -> R.drawable.ic_prod_151
        152 -> R.drawable.ic_prod_152
        153 -> R.drawable.ic_prod_153
        154 -> R.drawable.ic_prod_154
        155 -> R.drawable.ic_prod_155
        156 -> R.drawable.ic_prod_156
        157 -> R.drawable.ic_prod_157
        158 -> R.drawable.ic_prod_158
        159 -> R.drawable.ic_prod_159
        160 -> R.drawable.ic_prod_160
        else -> android.R.drawable.ic_menu_gallery
    }

    @DrawableRes
    fun shopVectorFor(index: Int): Int = when (index) {
        1 -> R.drawable.ic_shop_001
        2 -> R.drawable.ic_shop_002
        3 -> R.drawable.ic_shop_003
        4 -> R.drawable.ic_shop_004
        5 -> R.drawable.ic_shop_005
        6 -> R.drawable.ic_shop_006
        7 -> R.drawable.ic_shop_007
        8 -> R.drawable.ic_shop_008
        9 -> R.drawable.ic_shop_009
        10 -> R.drawable.ic_shop_010
        11 -> R.drawable.ic_shop_011
        12 -> R.drawable.ic_shop_012
        13 -> R.drawable.ic_shop_013
        14 -> R.drawable.ic_shop_014
        15 -> R.drawable.ic_shop_015
        16 -> R.drawable.ic_shop_016
        17 -> R.drawable.ic_shop_017
        18 -> R.drawable.ic_shop_018
        19 -> R.drawable.ic_shop_019
        20 -> R.drawable.ic_shop_020
        21 -> R.drawable.ic_shop_021
        22 -> R.drawable.ic_shop_022
        23 -> R.drawable.ic_shop_023
        24 -> R.drawable.ic_shop_024
        25 -> R.drawable.ic_shop_025
        26 -> R.drawable.ic_shop_026
        27 -> R.drawable.ic_shop_027
        28 -> R.drawable.ic_shop_028
        29 -> R.drawable.ic_shop_029
        30 -> R.drawable.ic_shop_030
        31 -> R.drawable.ic_shop_031
        32 -> R.drawable.ic_shop_032
        33 -> R.drawable.ic_shop_033
        34 -> R.drawable.ic_shop_034
        35 -> R.drawable.ic_shop_035
        36 -> R.drawable.ic_shop_036
        37 -> R.drawable.ic_shop_037
        38 -> R.drawable.ic_shop_038
        39 -> R.drawable.ic_shop_039
        40 -> R.drawable.ic_shop_040
        41 -> R.drawable.ic_shop_041
        42 -> R.drawable.ic_shop_042
        43 -> R.drawable.ic_shop_043
        44 -> R.drawable.ic_shop_044
        45 -> R.drawable.ic_shop_045
        46 -> R.drawable.ic_shop_046
        47 -> R.drawable.ic_shop_047
        48 -> R.drawable.ic_shop_048
        49 -> R.drawable.ic_shop_049
        50 -> R.drawable.ic_shop_050
        51 -> R.drawable.ic_shop_051
        52 -> R.drawable.ic_shop_052
        53 -> R.drawable.ic_shop_053
        54 -> R.drawable.ic_shop_054
        55 -> R.drawable.ic_shop_055
        56 -> R.drawable.ic_shop_056
        57 -> R.drawable.ic_shop_057
        58 -> R.drawable.ic_shop_058
        59 -> R.drawable.ic_shop_059
        60 -> R.drawable.ic_shop_060
        61 -> R.drawable.ic_shop_061
        62 -> R.drawable.ic_shop_062
        63 -> R.drawable.ic_shop_063
        64 -> R.drawable.ic_shop_064
        65 -> R.drawable.ic_shop_065
        66 -> R.drawable.ic_shop_066
        67 -> R.drawable.ic_shop_067
        68 -> R.drawable.ic_shop_068
        69 -> R.drawable.ic_shop_069
        70 -> R.drawable.ic_shop_070
        71 -> R.drawable.ic_shop_071
        72 -> R.drawable.ic_shop_072
        73 -> R.drawable.ic_shop_073
        74 -> R.drawable.ic_shop_074
        75 -> R.drawable.ic_shop_075
        76 -> R.drawable.ic_shop_076
        77 -> R.drawable.ic_shop_077
        78 -> R.drawable.ic_shop_078
        79 -> R.drawable.ic_shop_079
        80 -> R.drawable.ic_shop_080
        81 -> R.drawable.ic_shop_081
        82 -> R.drawable.ic_shop_082
        83 -> R.drawable.ic_shop_083
        84 -> R.drawable.ic_shop_084
        85 -> R.drawable.ic_shop_085
        else -> R.drawable.ic_shop_085
    }

    @DrawableRes
    fun drawableForIconKey(iconKey: String?): Int {
        val key = iconKey?.trim()?.lowercase().orEmpty()
        if (key.startsWith("ic_prod_")) {
            val id = key.removePrefix("ic_prod_").toIntOrNull()
            if (id != null && id in 1..160) return drawableFor(id)
        }
        if (key.startsWith("ic_shop_")) {
            val idx = key.removePrefix("ic_shop_").toIntOrNull()
            if (idx != null && idx in 1..85) return shopVectorFor(idx)
        }
        return R.drawable.ic_shop_085
    }

    fun isCustomProduct(productId: Int): Boolean = productId >= 10001

    fun customShapeFallback(categoryCode: String): String = when (categoryCode) {
        "GREEN" -> "LEAFY"
        "BEAN" -> "POD"
        "TUBER" -> "ROOT"
        "FRUIT" -> "BUNCH"
        else -> "ROUND"
    }
}
