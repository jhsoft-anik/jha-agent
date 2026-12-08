---
name: whatsapp
display: WhatsApp
packages: ["com.whatsapp", "com.whatsapp.w4b"]
aliases: ["WhatsApp", "Whats App", "whatsapp", "WA", "হোয়াটসঅ্যাপ", "وٹس اپ"]
sites: ["whatsapp.com"]
open: WhatsApp
description: 聊天、群和 WhatsApp Business
---
## 是什么
WhatsApp 是即时通讯 App。手机上的正式包名是 `com.whatsapp`;商家版
WhatsApp Business 是 `com.whatsapp.w4b`,界面相近但账号和会话是分开的。
网站知识见 `whatsapp.com`。

## 打开哪一版
用户说 WhatsApp 就用 `com.whatsapp`;明确说 Business、商家版、生意号才用
`com.whatsapp.w4b`。同一个联系人在两个版本里可能是两个会话,发错版本等于
用错账号,发之前先看 App 名和账号。

## 界面
- 底部标签通常是 Chats/চ্যাট、Calls/কল、Updates/আপডেট、Settings/সেটিংস;
  不同版本和系统语言下位置、文字会变。
- 会话列表右上或右下有 New chat/নতুন চ্যাট 和 Search/খুঁজুন。
- 搜索框输入名字或号码后,结果分 Chats、Contacts、Messages 三组;同名的人、
  群和广播列表很多,先切到 Contacts 或打开资料核对号码、头像、共同群。
- 联系人资料页有 Message/বার্তা、Call/কল 和共同群;群里点标题看 Group info/
  গ্রুপের তথ্য 和成员。

## 发消息步骤
1. 已有会话就从 Chats 列表点开;新联系人从 New chat 选,或搜索后切到
   Contacts。用户给了号码时按号码核对,不要凭头像猜。
2. 点底部输入框(Type a message/একটি বার্তা লিখুন),输入正文。多行内容用
   换行键,不要直接按回车——有的输入法回车就发送。
3. **发送是对外动作**:点发送时会弹确认卡。先把 App、会话标题/收件人、正文(和
   附件)核对清楚,同意后才发。用户只让拟稿就把稿子给他,不要自己发。
4. 点纸飞机 Send/পাঠান。发出后底部应立刻出现新气泡;看气泡状态:
   时钟=发送中,单勾=已到服务器,双勾=已送达,蓝双勾=已读。
   没看到新气泡时不要连续点发送,先回会话核对,避免发两遍。
5. 附件点输入框旁的 +/回形针,选 Camera/ক্যামেরা、Gallery/গ্যালারি、
   Document/নথি 等;附件同样先让用户确认。语音消息不要替用户按住录音;
   需要发语音时把手机交给用户。

## 快一点(收件人和正文都已确定)
把搜索、选人、输入放进**一次** `phone_run`,用 `wait` 等每一屏出现,不要一步一轮:

1. `{"op":"tap","targetText":"<屏幕上的搜索/New chat>"}`,
   `{"op":"type","text":"<名字或号码>"}`;
2. `{"op":"wait","targetText":"<名字>","timeoutMs":4000}`,
   `{"op":"tap","targetText":"<名字>"}`;
3. 会话打开后 `{"op":"tap","resourceId":"com.whatsapp:id/entry"}`,
   `{"op":"type","text":"<正文>"}`。

发送单独一步:`{"op":"tap","resourceId":"com.whatsapp:id/send"}`。JHA 的确认卡会
停在这一步,核对 App、收件人和正文后再同意(用户在设置里把审批开成 Approved 时
不弹卡,直接发——那是用户的明确选择,照常把收件人和正文核对清楚再点)。注意发送键的资源 ID 是完整的
`com.whatsapp:id/send`,不要只写 `send`(会带出表情按钮
`com.whatsapp:id/send_emoticon_button`)。这一步报 target_not_found 时,先看当前屏:
正文还在输入框、发送键已出现,就改用 `{"op":"tap","targetText":"Send"}`
(孟加拉语界面用「পাঠান」)再试一次,不要连点。`com.whatsapp:id/entry` / `send`
在商家版通常相同;找不到时 `phone_run` 会停下,照当时的屏幕改用文字或坐标,
不要连续重试。发出后只看一次底部的新气泡。

## 读消息
打开会话读正文、时间和发送人;往上滚看更早的记录。未读以列表里的绿点/
数字为准。群聊里核对发言人和引用的是哪条消息;看不清成员时就说不知道,
不要编造。通知栏里的 Reply 可以直接回,但先确认通知属于哪个会话。

## 群聊和广播
群名、群头像可能相同;从 Group info 核对成员或邀请人。广播列表不是群,
回复会单独发给每个人。发群消息前把群名和成员数念给用户确认。

## 已知现象和容易出错
- 注册、短信验证码、换号、恢复备份都不要代办;关联设备二维码也交给用户。
- 第一次使用可能弹联系人权限、通知权限、麦克风权限;不要替用户点允许,
  告诉用户去点。
- 双开/应用分身/工作资料里可能还有一份 WhatsApp,包名或用户空间不同;
  先问用户用哪个账号。
- 界面语言随系统,英文和孟加拉语标签都可能出现;按位置和图标认,不要只
  认一种文字。
- 消息旁红色感叹号表示发送失败;可以点按重试,但要先告诉用户,并确认
  之前那条确实没发出去。
- 删除消息、拉黑、举报、退出群是不可逆或影响他人的操作,必须单独确认。
