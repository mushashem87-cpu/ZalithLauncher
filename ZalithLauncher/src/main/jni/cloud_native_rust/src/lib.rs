#![no_std]

/// 64-bit FNV-1a hash. This is a utility hash, not a cryptographic primitive.
#[no_mangle]
pub extern "C" fn cloud_fnv1a64(data: *const u8, len: usize) -> u64 {
    if data.is_null() && len != 0 { return 0; }
    let mut hash: u64 = 0xcbf29ce484222325;
    let mut i = 0usize;
    while i < len {
        // SAFETY: caller promises `data` points to `len` readable bytes.
        let byte = unsafe { *data.add(i) };
        hash ^= byte as u64;
        hash = hash.wrapping_mul(0x100000001b3);
        i += 1;
    }
    hash
}

#[cfg(not(test))]
#[panic_handler]
fn panic(_: &core::panic::PanicInfo<'_>) -> ! {
    loop { core::hint::spin_loop(); }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn known_vector() {
        let value = b"hello";
        assert_eq!(cloud_fnv1a64(value.as_ptr(), value.len()), 0xa430d84680aabd0b);
    }
}
