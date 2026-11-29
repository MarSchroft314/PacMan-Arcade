Option Explicit
Dim shell, files, folder, jarFile
Set shell = CreateObject("WScript.Shell")
Set files = CreateObject("Scripting.FileSystemObject")
folder = files.GetParentFolderName(WScript.ScriptFullName)
jarFile = files.BuildPath(folder, "PacManArcade.jar")
shell.CurrentDirectory = folder
If Not files.FileExists(jarFile) Then
    MsgBox "Run BuildPacMan.bat first to create the game.", vbInformation, "Pac-Man Arcade"
    WScript.Quit 1
End If
On Error Resume Next
shell.Run "javaw -jar """ & jarFile & """", 1, False
If Err.Number <> 0 Then
    MsgBox "Could not start Java. Install Java 17 or newer, or use RunPacMan.bat to see the error.", vbExclamation, "Pac-Man Arcade"
End If
