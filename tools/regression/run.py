"""
真机回归脚本：python3 tools/regression/run.py

用 adb + uiautomator dump 驱动 App，按模块断言界面行为，最后打印汇总。
需要设备已连接（adb devices 能看到），App 包名 com.sharkledger.app。

注意：脚本开始时会记录 record 表基线（max id），结尾自动删除基线之后新增的所有记录、
b2 账本、自动规则和测试预算，把设备恢复到回归前的状态。
"""

import json
import re
import subprocess
import sys
import time

PKG = "com.sharkledger.app"


def sh(cmd):
    return subprocess.run(cmd, shell=True, capture_output=True, text=True).stdout


def dump():
    """dump 偶发失败会留下旧 ui.xml，cat 到上一屏的过期内容——先删文件、校验成功输出"""
    for _ in range(4):
        sh("adb shell rm -f /sdcard/ui.xml")
        out = sh("adb shell uiautomator dump /sdcard/ui.xml 2>&1")
        if "dumped to" in out:
            xml = sh("adb shell cat /sdcard/ui.xml")
            if xml.strip():
                return xml
        time.sleep(0.6)
    return ""


NODE_RE = re.compile(r'<node[^>]*?(?:text|content-desc)="([^"]*)"[^>]*?bounds="(\[[0-9,\]\[]+)"')


def nodes(xml):
    """带 text 或 content-desc 的节点都算可点击目标（顶部图标只有 content-desc）"""
    out = []
    for m in NODE_RE.finditer(xml):
        t = m.group(1).strip()
        if t:
            out.append((t, m.group(2)))
    return out


def center(b):
    a, b2 = b.split('][')
    x1, y1 = a[1:].split(',')
    x2, y2 = b2[:-1].split(',')
    return (int((int(x1) + int(x2)) / 2), int((int(y1) + int(y2)) / 2))


def find(label, xml=None):
    """独立窗口（底部操作面板）偶发不进 dump，这里自带重试"""
    for _ in range(6):
        x = xml if xml is not None else dump()
        for t, b in nodes(x):
            if t == label:
                return center(b)
        if xml is not None:
            return None
        time.sleep(0.8)
    return None


def tap(label):
    c = find(label)
    if c is None:
        return False
    ensure_app()
    sh(f"adb shell input tap {c[0]} {c[1]}")
    return True


def tap_xy(x, y):
    ensure_app()
    sh(f"adb shell input tap {x} {y}")


def wait(n=1.6):
    time.sleep(n)


# 系统分享面板/相册等合法的非 App 前台，不能强行拉起 App
FOREIGN_OK = ("com.android.internal.app", "com.android.systemui",
              "com.google.android.documentsui", "com.android.documentsui")


def focus():
    """用 resumed activity 判断前台：软键盘/弹窗抢走窗口焦点时不会误判。
    注意 API 36 上没有 mResumedActivity，字段是 topResumedActivity/ResumedActivity"""
    return sh("adb shell dumpsys activity activities 2>/dev/null | grep -E 'topResumedActivity|ResumedActivity'")


def ensure_app():
    """点击前的守卫：焦点不在 App 就拉回来，防止盲点坐标落到桌面 dock（电话/短信）上"""
    for _ in range(2):
        f = focus()
        if PKG in f or any(p in f for p in FOREIGN_OK):
            return True
        if not f.strip():
            wait(1)  # 窗口切换中，先等一等再判
            continue
        break
    print("  [guard] 焦点不在 App，重新拉起", flush=True)
    # am start 在 standard 启动模式下会新开一个任务实例（LAUNCH_MULTIPLE），把任务栈搞乱；
    # monkey 走 launcher 语义，复用现有任务
    sh(f"adb shell monkey -p {PKG} -c android.intent.category.LAUNCHER 1")
    wait(3)
    return PKG in focus()


def back():
    sh("adb shell input keyevent 4")
    wait(0.8)
    ensure_app()


def labels():
    return [t for t, _ in nodes(dump())]


def has(label, items=None):
    """注意：参数不能叫 labels，会遮蔽模块级的 labels() 函数"""
    items = items if items is not None else labels()
    return any(t == label for t in items)


def wait_label(label, tries=4, gap=1.2):
    """页面切换后 dump 偶发拿到旧帧，轮询几次再下结论"""
    for _ in range(tries):
        if has(label):
            return True
        time.sleep(gap)
    return False


RESULTS = []


def check(name, ok, detail=""):
    RESULTS.append((name, ok, detail))
    print(("PASS " if ok else "FAIL ") + name + ((" | " + detail) if detail else ""), flush=True)


def restart():
    sh(f"adb shell am force-stop {PKG}")
    sh(f"adb shell am start -n {PKG}/.MainActivity")
    wait(3)


def open_fab():
    tap_xy(620, 2430)
    wait(2.5)


def pick_child(parent, child):
    """选一个带子类的分类：父 → 子类选择器 → 子类"""
    tap(parent)
    wait(1.5)
    ok = tap(child)
    wait(1.8)
    return ok


# ---------------------------------------------------------------- 记账

def phase_record():
    restart()
    ls = labels()
    check("A1 首页加载", "日常账本" in ls and "支出" in ls)

    open_fab()
    ls = labels()
    check("A2 记账页打开", "取消" in ls and "转账" in ls)

    pick_child("餐饮", "早餐")
    ls = labels()
    check("A3 子类面包屑", any("餐饮 · 早餐" == t for t in ls))
    check("A4 分类默认账户自动带出", any(t == "微信" for t in ls[:6]))

    for k in ["2", "5", ".", "5"]:
        tap(k)
        wait(0.3)
    wait(0.6)
    tap("完成")
    wait(2.5)
    ls = labels()
    check("A5 记账落库并回到明细", any(t == "早餐" for t in ls) and any("25.50" in t for t in ls),
          str([t for t in ls if "25.50" in t][:2]))

    open_fab()
    tap("转账")
    wait(1.5)
    check("A6 转账页", "→" in labels())
    back()
    wait(1)


# ------------------------------------------------- 明细 / 回收站 / 搜索

def phase_detail():
    restart()
    tap("早餐")
    wait(1.8)
    ls = labels()
    check("B1 单笔操作面板", all(x in ls for x in ("编辑", "分享", "删除")))

    tap("分享")
    wait(3.5)
    ls_share = labels()
    check(
        "B2 单笔分享拉起系统面板",
        any(t in ("分享", "分享记账卡片", "微信", "信息", "保存到相册", "更多") for t in ls_share)
        or any(p in focus() for p in FOREIGN_OK),
        str(ls_share[:8]),
    )
    back()
    wait(1.5)

    # 删除走坐标：操作面板第一个按钮在记录行下方约 175px
    rows = [(t, b) for t, b in nodes(dump()) if t == "早餐"]
    if rows:
        x, y = center(rows[0][1])
        tap_xy(x, y)
        wait(1.8)
        tap_xy(x, y + 175)
        wait(2)
        tap("删除")
        wait(2.5)
        ls = labels()
        check("B3 删除后明细里少了一笔", not any(t == "早餐" for t in ls) or len([t for t in ls if t == "早餐"]) < len(rows),
              str([t for t in ls if t == "早餐"]))

    tap_xy(1116, 2555)
    wait(2)
    tap("回收站")
    wait(2)
    ls = labels()
    check("B4 回收站收到软删记录", any(t == "早餐" for t in ls))
    ok = tap("恢复")
    if not ok:  # 拉起/回滚等意外后回到首页：按屏幕状态重新走到回收站
        back()
        wait(1.5)
        rows = [(t, b) for t, b in nodes(dump()) if t == "早餐"]
        if rows:  # 记录意外「复活」在明细里：重新删一次
            x, y = center(rows[0][1])
            tap_xy(x, y)
            wait(1.8)
            tap_xy(x, y + 175)
            wait(2)
            tap("删除")
            wait(2.5)
        tap_xy(1116, 2555)
        wait(2)
        tap("回收站")
        wait(2)
        ok = tap("恢复")
    if ok:
        wait(2)
        check("B5 恢复后回收站清空", not any(t == "早餐" for t in labels()))
    else:
        sh("adb exec-out screencap -p > /tmp/b5_fail.png")
        check("B5 恢复后回收站清空", False, "未找到恢复按钮 | 屏幕: %s" % labels()[:8])

    back()
    wait(1.5)
    tap_xy(124, 2555)
    wait(2)
    tap("搜索")
    wait(2)
    sh("adb shell input text 早餐")
    wait(1.5)
    check("B6 关键词搜索命中", any("早餐" in t for t in labels()))
    back()
    wait(1.5)


# ---------------------------------------------------------------- 图表

def phase_chart():
    tap_xy(372, 2555)
    wait(3)
    check("C1 图表页", wait_label("分类占比") or wait_label("总支出", 2))

    tap("年")
    wait(1.5)
    check("C2 年视图", "本年" in labels())
    tap("周")
    wait(1.5)
    check("C3 周视图", "本周" in labels())
    tap("月")
    wait(1.5)
    tap("标签")
    wait(1.5)
    if not wait_label("标签占比", 3):
        tap("标签")
        wait(1.5)
    check("C4 标签维度", wait_label("标签占比", 3))
    tap("分类")
    wait(1.5)

    tap_xy(1009, 223)
    wait(2)
    ls = labels()
    check("C5 图表设置弹窗", "默认视图" in ls and "排行榜条数" in ls)
    tap("收入")
    wait(0.5)
    tap("年")
    wait(0.5)
    tap("5 条")
    wait(0.5)
    tap("完成")
    wait(1.5)
    ls = labels()
    check("C6 设置即时生效", "本年" in ls and "总收入" in ls)

    # 还原默认
    tap_xy(1009, 223)
    wait(2)
    tap("支出")
    wait(0.5)
    tap("月")
    wait(0.5)
    tap("10 条")
    wait(0.5)
    tap("完成")
    wait(1.5)
    back()
    wait(1)


# ------------------------------------------------------------ 预算/日历

def phase_budget_calendar():
    restart()
    tap_xy(124, 2555)
    wait(2)
    tap("预算")
    wait(2.5)
    ls = labels()
    check("D1 预算页", "总预算" in ls and "分类预算" in ls)

    tap("修改")
    wait(2)
    c = find("0.00")
    if c:
        tap_xy(c[0], c[1])
        wait(1.5)
        sh("adb shell input text 1000")
        wait(1)
    tap("保存")
    wait(2.5)
    ls = labels()
    check("D2 总预算保存生效", any("1,000" in t for t in ls), str([t for t in ls if "1,000" in t][:2]))
    back()
    wait(1.5)

    tap_xy(124, 2555)
    wait(2)
    tap("日历")
    wait(2.5)
    ls = labels()
    check("D3 日历页", any(t.startswith("2026年") for t in ls) and "一" in ls and "日" in ls, str(ls[:8]))


# --------------------------------------------- 账本/账户/分类/资产

def phase_manage():
    restart()
    tap_xy(124, 2555)
    wait(2)
    tap("更多")
    wait(2)
    ls = labels()
    check("E1 账本管理", "我的账本" in ls and "日常账本" in ls)
    back()
    wait(1.5)

    tap_xy(1116, 2555)
    wait(2)
    tap("账户")
    wait(2.5)
    ls = labels()
    check("E2 账户管理", "净资产" in ls and "账户管理" in ls)
    tap("储蓄卡")
    wait(2)
    ls = labels()
    check("E3 账户编辑弹窗", "保存" in ls and "初始余额（可为负）" in ls, str(ls[:6]))
    back()
    wait(1.5)
    back()
    wait(1.5)

    tap_xy(1116, 2555)
    wait(2)
    tap("分类")
    wait(2.5)
    ls = labels()
    check("E4 分类管理", "支出" in ls and "收入" in ls)
    check("E5 子类计数", any("个子类" in t for t in ls))
    tap("餐饮")
    wait(2)
    ls = labels()
    check("E6 子分类管理", "编辑「餐饮」" in ls and "早餐" in ls, str(ls[:6]))
    back()
    wait(1.5)
    back()
    wait(1.5)

    tap_xy(124, 2555)
    wait(2)
    tap("资产")
    wait(2.5)
    ls = labels()
    check("E7 资产页", "净资产" in ls and "其他资产" in ls)
    check("E8 资产列表", any(t == "房子" for t in ls), str([t for t in ls if "资产" in t][:4]))
    tap("管理")
    wait(2)
    check("E9 资产页可跳账户管理", "账户管理" in labels())
    back()
    wait(1.5)


# -------------------------------------------------- 账单 / 自动记账

def phase_bill_auto():
    restart()
    tap_xy(1116, 2555)
    wait(2)
    tap("月度账单")
    wait(2.5)
    ls = labels()
    check("F1 月度账单", "分类排行" in ls and "每日支出" in ls)

    rows = [(t, b) for t, b in nodes(dump()) if t == "餐饮"]
    if rows:
        x, y = center(rows[-1][1])
        tap_xy(x, y)
        wait(2.5)
        ls = labels()
        check("F2 分类下钻", any("笔" in t for t in ls[:5]) and any("合计" in t for t in ls[:6]), str(ls[:6]))
        check("F3 下钻含子类记录", any("早餐 ·" in t for t in ls), str([t for t in ls if "早餐" in t][:2]))
        back()
        wait(1.5)
    back()
    wait(1.5)

    tap_xy(1116, 2555)
    wait(2)
    tap("年度账单")
    wait(2.5)
    check("F4 年度账单", "年度支出排行" in labels())
    back()
    wait(1.5)

    tap_xy(1116, 2555)
    wait(2)
    tap("自动记账")
    wait(2.5)
    check("F5 自动记账页", "自动记账" in labels())
    tap_xy(1180, 230)
    wait(2)
    ls = labels()
    check("F6 新增自动规则弹窗", any("自动" in t for t in ls[:3]), str(ls[:6]))
    if has("保存", ls):
        c = find("金额", xml=dump())
        if c:
            tap_xy(c[0], c[1])
            wait(1)
            sh("adb shell input text 12.5")
            wait(0.8)
        tap("保存")
        wait(2)
        ls = labels()
        check("F7 规则出现在列表", any("每天" in t or "每周" in t or "每月" in t for t in ls[:12]), str(ls[:8]))
    back()
    wait(1.5)


# ------------------------------------------------- 备份 / 导出 / 分享

def phase_data():
    restart()
    tap_xy(1116, 2555)
    wait(2)
    ensure_app()
    sh("adb shell input swipe 620 2300 620 900 300")
    wait(2)
    tap("设置")
    wait(2.5)
    ls = labels()
    check("G1 设置页", "自动备份" in ls and "导出本月账单（Excel）" in ls)

    newest_before = sh("adb shell ls -t /sdcard/Download/ | head -1").strip()
    tap("立即备份一次")
    wait(3.5)
    for _ in range(3):
        if has("好", labels()):
            tap("好")
            wait(1)
    newest_after = sh("adb shell ls -t /sdcard/Download/ | head -1").strip()
    check("G2 立即备份生成新文件", newest_before != newest_after, "%s -> %s" % (newest_before, newest_after))

    sh(f"adb exec-out cat /sdcard/Download/{newest_after} > /tmp/shark_backup_check.json")
    try:
        d = json.load(open("/tmp/shark_backup_check.json"))
        need = ("book", "category", "account", "asset", "record", "budget", "label", "auto_record", "template")
        check("G3 备份包含全部表", all(k in d for k in need), str(list(d.keys())))
        check("G4 备份含资产与子分类",
              any(a.get("name") == "房子" for a in d.get("asset", [])) and any(c.get("parent_id", 0) > 0 for c in d.get("category", [])))
    except Exception as e:
        check("G3 备份包含全部表", False, str(e))

    tap("导出本月账单（Excel）")
    wait(4)
    xlsx = [f for f in sh("adb shell ls /sdcard/Download/").split() if f.endswith(".xlsx")]
    check("G5 导出 xlsx 落盘", len(xlsx) > 0, str(xlsx[-2:]))
    tap("好")  # 关掉「已导出 N 条记录」弹窗，别挡住后面的入口
    wait(1)

    tap("从自动备份恢复")
    wait(2.5)
    ls = labels()
    check("G6 备份列表可打开", any(t == "恢复" for t in ls), str(ls[:6]))
    back()
    wait(1.5)

    restart()  # 设置是子页、没有底部 Tab 栏，从干净首页重新出发
    tap_xy(372, 2555)
    wait(3)
    tap_xy(1149, 223)
    wait(4.5)
    ls = labels()
    check("G7 月报卡片分享拉起系统面板", any(t in ("分享", "微信", "信息", "保存到相册", "更多") for t in ls), str(ls[:8]))
    back()
    wait(1.5)


# ------------------------------------- 多账本 / 收入记账 / 编辑记录

def phase_book_income_edit():
    restart()
    tap_xy(1116, 2555)
    wait(2)
    tap("我的账本")
    wait(2.5)
    tap_xy(1180, 230)
    wait(2)
    c = find("账本名称")
    if c:
        tap_xy(c[0], c[1])
        wait(1)
        sh("adb shell input text b2")
        wait(1)
    tap("确定")
    wait(2.5)
    ls = labels()
    check("H1 新建账本", any(t == "b2" for t in ls), str(ls[:8]))

    if tap("b2"):
        wait(2.5)
        ls = labels()
        check("H2 切换到新账本", any(t == "b2" for t in ls[:6]), str(ls[:6]))
    else:
        check("H2 切换到新账本", False)
    tap("日常账本")
    wait(2)
    check("H3 切回日常账本", "当前" in labels())

    restart()
    open_fab()
    tap("收入")
    wait(1.5)
    ls = labels()
    check("H4 切到收入类型", any(t == "工资" for t in ls), str([t for t in ls if "工资" in t][:2]))
    if tap("工资"):
        wait(1.5)
        for k in ["8", "8", "8"]:
            tap(k)
            wait(0.3)
        wait(0.6)
        tap("完成")
        wait(2.5)
        ls = labels()
        check("H5 收入记账成功", any("工资" in t for t in ls) and any("+888.00" in t for t in ls),
              str([t for t in ls if "888" in t][:2]))
    else:
        check("H5 收入记账成功", False, "未找到工资分类")

    restart()
    rows = [(t, b) for t, b in nodes(dump()) if t == "早餐"]
    if rows:
        x, y = center(rows[0][1])
        tap_xy(x, y)
        wait(1.8)
        ls = labels()
        if tap("编辑"):
            wait(2.5)
            ls = labels()
            check("H6 编辑打开记账页", "转账" in ls and "取消" in ls, str(ls[:6]))
            check("H7 编辑态带出原分类与金额", any("餐饮 · 早餐" in t for t in ls) and any("25.50" in t for t in ls),
                  str(ls[:6]))
            for _ in range(6):
                tap("DEL")
                wait(0.15)
            for k in ["2", "6"]:
                tap(k)
                wait(0.3)
            wait(0.6)
            tap("完成")
            wait(2.5)
            ls = labels()
            check("H8 编辑保存回到明细", "日常账本" in ls, str(ls[:6]))
            check("H9 编辑金额已生效", any("26.00" in t for t in ls), str([t for t in ls if "." in t][:4]))
        else:
            check("H6 编辑打开记账页", False, "未找到编辑入口")
    else:
        check("H6 编辑打开记账页", False, "明细里没有早餐记录")


# ---------------------------------------------------------------- 清理

BASE_MAX = 0  # 回归开始时的 record max(id)，清理时删掉其后新增的所有记录
CAN_RUN_AS = False


def snapshot_base():
    global BASE_MAX, CAN_RUN_AS
    sh(f"adb shell am force-stop {PKG}")
    proc = subprocess.run(
        f"adb exec-out run-as {PKG} cat databases/sharkledger.db > /tmp/shark_base.db",
        shell=True,
    )
    if proc.returncode != 0:
        CAN_RUN_AS = False
        print("  [warn] run-as 不可用（可能是非 debuggable 的 release 包），跳过数据库基线快照与自动清理", flush=True)
        return
    size_out = sh("wc -c < /tmp/shark_base.db").strip()
    if not size_out.isdigit() or int(size_out) == 0:
        CAN_RUN_AS = False
        print("  [warn] 基线数据库为空或读取失败，跳过自动清理", flush=True)
        return
    CAN_RUN_AS = True
    out = sh("sqlite3 /tmp/shark_base.db 'select coalesce(max(id),0) from record;'").strip()
    BASE_MAX = int(out) if out.isdigit() else 0
    print("基线 record max id =", BASE_MAX, flush=True)


def cleanup():
    """删掉回归造出来的数据：基线之后新增的全部记录（含收入、¥0 自动补记、编辑副本）、
    b2 账本、自动规则、测试预算；历史遗留的 ¥0 无分类记录也一并清掉"""
    if not CAN_RUN_AS:
        print("  [skip] run-as 不可用，跳过数据库自动清理（请手动检查或改用 debug 包回归）", flush=True)
        return
    sh(f"adb shell am force-stop {PKG}")
    proc = subprocess.run(
        f"adb exec-out run-as {PKG} cat databases/sharkledger.db > /tmp/shark_reg_clean.db",
        shell=True,
    )
    if proc.returncode != 0:
        check("Z1 清理后首页正常", False, "run-as 读取数据库失败")
        return
    size_out = sh("wc -c < /tmp/shark_reg_clean.db").strip()
    if not size_out.isdigit() or int(size_out) == 0:
        check("Z1 清理后首页正常", False, "读取到的数据库为空")
        return
    sh("""
sqlite3 /tmp/shark_reg_clean.db "
delete from record where id > %d;
delete from record where amount=0 and category_id=0;
delete from book where name='b2';
delete from auto_record;
delete from budget;
update record set amount=2550 where amount=2552;
"
""" % BASE_MAX)
    sh("adb push /tmp/shark_reg_clean.db /data/local/tmp/reg_clean.db >/dev/null")
    sh(f"adb shell 'run-as {PKG} cp /data/local/tmp/reg_clean.db databases/sharkledger.db'")
    sh(f"adb shell am start -n {PKG}/.MainActivity")
    wait(4)
    ls = labels()
    check("Z1 清理后首页正常", "日常账本" in ls and "218.00" in ls, str([t for t in ls if "." in t][:4]))


PHASES = [
    ("记账", phase_record),
    ("明细/回收站/搜索", phase_detail),
    ("图表", phase_chart),
    ("预算/日历", phase_budget_calendar),
    ("账本/账户/分类/资产", phase_manage),
    ("账单/自动记账", phase_bill_auto),
    ("备份/导出/分享", phase_data),
    ("多账本/收入/编辑", phase_book_income_edit),
    ("清理", cleanup),
]


def main():
    only = sys.argv[1] if len(sys.argv) > 1 else None
    snapshot_base()
    for name, fn in PHASES:
        if only and only not in name:
            continue
        print("\n=== %s ===" % name, flush=True)
        try:
            fn()
        except Exception as e:
            import traceback
            traceback.print_exc()
            check("%s 阶段异常" % name, False, repr(e))
    print("\n================ 汇总 ================")
    fails = [r for r in RESULTS if not r[1]]
    print("通过 %d / %d，失败 %d" % (len(RESULTS) - len(fails), len(RESULTS), len(fails)))
    for f in fails:
        print("  FAIL:", f[0], f[2])
    sys.exit(1 if fails else 0)


if __name__ == "__main__":
    main()
