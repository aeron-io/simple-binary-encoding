// TEMP: CodeQL canary, checking this folder is scanned. Each line marked below should raise an alert.
#![allow(warnings)]

pub fn codeql_canary() -> i32 {
    let unused_variable = 1; // rust/unused-variable
    let mut unused_value = 2;
    unused_value = 3; // rust/unused-value
    let null: *const i32 = std::ptr::null();
    unsafe { *null } // rust/access-invalid-pointer
}
