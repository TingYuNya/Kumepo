#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

use std::process::Command;

#[tauri::command]
fn kumepo_runner_status() -> Result<String, String> {
    let output = Command::new("kumepo")
        .arg("status")
        .output()
        .map_err(|e| format!("Kumepo Runner CLI not found in PATH: {e}"))?;
    String::from_utf8(output.stdout).map_err(|e| e.to_string())
}

fn main() {
    tauri::Builder::default()
        .invoke_handler(tauri::generate_handler![kumepo_runner_status])
        .run(tauri::generate_context!())
        .expect("error while running Kumepo Desktop");
}
