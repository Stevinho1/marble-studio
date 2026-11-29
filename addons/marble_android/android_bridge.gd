class_name MarbleAndroidBridge
extends RefCounted

const SINGLETON_NAME := "MarbleStudioAndroid"
var _native: Object

func _init() -> void:
    if Engine.has_singleton(SINGLETON_NAME):
        _native = Engine.get_singleton(SINGLETON_NAME)

func is_available() -> bool:
    return _native != null

func start_recording() -> String:
    return "Plugin Android indisponível" if _native == null else str(_native.call("startRecording"))

func stop_recording() -> String:
    return "Plugin Android indisponível" if _native == null else str(_native.call("stopRecording"))

func is_recording() -> bool:
    return _native != null and bool(_native.call("isRecording"))

func recording_status() -> String:
    return "Plugin Android indisponível" if _native == null else str(_native.call("getRecordingStatus"))

func install_apk(path: String) -> String:
    return "Plugin Android indisponível" if _native == null else str(_native.call("installApk", path))
