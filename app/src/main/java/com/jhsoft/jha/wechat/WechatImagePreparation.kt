package com.jhsoft.jha.wechat

import com.jhsoft.jha.channel.PreparedInboundImage
import com.jhsoft.jha.channel.prepareInboundImage
import com.jhsoft.jha.core.cap.wechat.WechatDownloadedImage

internal fun prepareWechatImage(image: WechatDownloadedImage): PreparedWechatImage =
    prepareInboundImage(image.bytes, image.extension)
