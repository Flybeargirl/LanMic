@echo off
chcp 65001 >nul
echo 正在为 LanMic 添加 Windows 防火墙入站放行规则 (UDP 19876 / 19877)...
netsh advfirewall firewall delete rule name="LanMic Audio UDP" >nul 2>&1
netsh advfirewall firewall delete rule name="LanMic Discovery UDP" >nul 2>&1
netsh advfirewall firewall add rule name="LanMic Audio UDP" dir=in action=allow protocol=UDP localport=19876 profile=private,domain
netsh advfirewall firewall add rule name="LanMic Discovery UDP" dir=in action=allow protocol=UDP localport=19877 profile=private,domain
echo 完成！如果提示拒绝访问，请右键本脚本选择“以管理员身份运行”。
pause
