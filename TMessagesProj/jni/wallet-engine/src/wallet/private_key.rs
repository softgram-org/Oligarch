//! Raw Ed25519 private keys as the anchor of a Wallet rev00 account.
//!
//! A rotation mnemonic is one way to hold the anchor key; a private-key secret
//! holds the 32-byte Ed25519 seed itself. Nothing on chain records how the
//! anchor was produced, so the account address, deployment, signing, key
//! rotation, the key-changed log, and encrypted comments behave exactly as for
//! a rotation mnemonic with the same anchor key.
//!
//! A private-key secret is one token, the key, before the wallet's first key
//! rotation. A rotation keeps the key as the anchor and appends the 12-word
//! signing half it generated, exactly as it replaces words 13-24 of a
//! rotation mnemonic. The engine stores the key as 64 lowercase hex digits;
//! import also accepts 128 hex digits (seed followed by its public key), an
//! optional `0x` prefix, and standard or URL-safe base64 of either length.
//!
//! A private key never matches a BIP-39 word, so the two secret forms cannot
//! be confused, and [`detect_mnemonic_schemes`](super::detect_mnemonic_schemes)
//! keeps reporting no scheme for a private key.

use std::collections::HashMap;
use std::fmt;
use std::fmt::Write as _;

use base64::Engine as _;
use base64::engine::general_purpose::{STANDARD, STANDARD_NO_PAD, URL_SAFE, URL_SAFE_NO_PAD};
use ed25519_dalek::SigningKey;
use ton::ton_core::types::TonAddress;
use zeroize::Zeroizing;

use super::WalletLifecycleError;
use super::crypto::{
    RotationKeys, derive_half_key, derive_rotation_keys, derive_wallet_public_state,
};
use super::key_history::{KeyChange, decrypt_old_private_key};
use super::mnemonic::{Bip39Half, HALF_WORD_COUNT, MnemonicError, RotationMnemonic};
use crate::Network;

/// Bytes in an Ed25519 private key seed.
const SEED_LEN: usize = 32;

/// Bytes in a seed followed by its public key, the libsodium secret-key layout.
const KEY_PAIR_LEN: usize = 64;

/// Room for the longest canonical secret: 64 hex digits, a space, and a
/// 12-word half of words up to eight letters, so pushing never reallocates.
const CANONICAL_CAPACITY: usize = 192;

/// A failure while reading a stored or entered wallet secret.
#[derive(Debug, thiserror::Error)]
pub(crate) enum WalletSecretError {
    #[error(transparent)]
    Mnemonic(#[from] MnemonicError),
    #[error(
        "a private key is followed by no words or by one {HALF_WORD_COUNT}-word half, got {got}"
    )]
    SigningHalfWordCount { got: usize },
}

/// Every form of the secret a wallet account can be recovered from.
pub(crate) enum WalletSecret {
    /// A rotation mnemonic: 12 words before rotation, 24 after.
    Rotation(RotationMnemonic),
    /// A raw anchor key, plus the signing half once the key was rotated.
    PrivateKey(PrivateKeySecret),
}

/// A raw Ed25519 anchor key and, after a key rotation, the signing half.
pub(crate) struct PrivateKeySecret {
    anchor: SigningKey,
    signing: Option<Bip39Half>,
}

impl fmt::Debug for WalletSecret {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self {
            Self::Rotation(mnemonic) => f.debug_tuple("Rotation").field(mnemonic).finish(),
            Self::PrivateKey(_) => f
                .debug_tuple("PrivateKey")
                .field(&"***REDACTED***")
                .finish(),
        }
    }
}

impl WalletSecret {
    /// Parses a whitespace-separated secret.
    ///
    /// A first token that decodes as a private key selects the private-key
    /// form; anything else must be a rotation mnemonic.
    pub(crate) fn parse(phrase: &str) -> Result<Self, WalletSecretError> {
        let tokens = phrase.split_whitespace().collect::<Vec<_>>();
        if let Some((first, rest)) = tokens.split_first()
            && let Some(seed) = decode_private_key(first)
        {
            let signing = match rest.len() {
                0 => None,
                HALF_WORD_COUNT => Some(Bip39Half::new(rest)?),
                got => return Err(WalletSecretError::SigningHalfWordCount { got }),
            };
            return Ok(Self::PrivateKey(PrivateKeySecret {
                anchor: SigningKey::from_bytes(&seed),
                signing,
            }));
        }
        Ok(Self::Rotation(RotationMnemonic::parse(phrase)?))
    }

    /// Derives the anchor and current signing keys.
    ///
    /// Before rotation the signing key of a private-key secret is the anchor.
    pub(crate) fn keys(&self) -> RotationKeys {
        match self {
            Self::Rotation(mnemonic) => derive_rotation_keys(mnemonic),
            Self::PrivateKey(secret) => RotationKeys {
                anchor: secret.anchor.clone(),
                signing: secret
                    .signing
                    .as_ref()
                    .map_or_else(|| secret.anchor.clone(), derive_half_key),
            },
        }
    }

    /// The part of the secret that a key rotation keeps: words 1-12 of a
    /// rotation mnemonic, or the private key in canonical hex.
    pub(crate) fn anchor_text(&self) -> Result<Zeroizing<String>, fmt::Error> {
        match self {
            Self::Rotation(mnemonic) => Ok(mnemonic.anchor().to_phrase()),
            Self::PrivateKey(secret) => {
                let mut text = Zeroizing::new(String::with_capacity(CANONICAL_CAPACITY));
                push_hex(&mut text, secret.anchor.as_bytes())?;
                Ok(text)
            }
        }
    }
}

/// Rewrites an entered private-key secret into the stored form.
///
/// Returns `None` for anything that is not a valid private-key secret, which
/// leaves rotation mnemonics exactly as the user entered them.
pub(crate) fn canonical_private_key_secret(phrase: &str) -> Option<Zeroizing<String>> {
    let WalletSecret::PrivateKey(secret) = WalletSecret::parse(phrase).ok()? else {
        return None;
    };
    private_key_secret_text(&secret.anchor, secret.signing.as_ref())
}

/// The stored form: the anchor key in hex, then the signing half if any.
fn private_key_secret_text(
    anchor: &SigningKey,
    signing: Option<&Bip39Half>,
) -> Option<Zeroizing<String>> {
    let mut text = Zeroizing::new(String::with_capacity(CANONICAL_CAPACITY));
    push_hex(&mut text, anchor.as_bytes()).ok()?;
    if let Some(signing) = signing {
        text.push(' ');
        text.push_str(&signing.to_phrase());
    }
    Some(text)
}

/// Why the words a key rotation installed did not rebuild a wallet's secret.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub(crate) enum RotatedSecretError {
    /// No rotation in the history installed the key of the words.
    NotInHistory,
    /// A later rotation replaced the key of the words.
    Replaced,
    /// The history leads to an anchor key of another wallet.
    OtherWallet,
    /// The anchor key does not derive a wallet state.
    Derivation,
}

/// Reads entered words as one 12-word signing half and derives its key.
pub(crate) fn signing_half(words: &[String]) -> Option<(Bip39Half, SigningKey)> {
    let joined = Zeroizing::new(words.join(" "));
    let refs = joined.split_whitespace().collect::<Vec<_>>();
    let half = Bip39Half::new(&refs).ok()?;
    let key = derive_half_key(&half);
    Some((half, key))
}

/// Rebuilds the private-key secret of a rotated wallet from its current half.
///
/// Every rotation publishes the key it replaced, encrypted with the key it
/// installs, and before the first rotation the signing key is the anchor. So
/// walking `changes` back from `current` ends at the anchor key, which must
/// open `address`. `changes` is newest first, and the newest rotation must be
/// the one that installed `current`. The result is the anchor followed by
/// `half`.
pub(crate) fn rotated_secret(
    current: &SigningKey,
    half: &Bip39Half,
    changes: &[KeyChange],
    address: &TonAddress,
    network: Network,
) -> Result<Zeroizing<String>, RotatedSecretError> {
    let installed_by: HashMap<[u8; 32], [u8; 32]> = changes
        .iter()
        .map(|change| (change.new_public_key, change.encrypted_old_private_key))
        .collect();
    let public_key = current.verifying_key().to_bytes();
    if !installed_by.contains_key(&public_key) {
        return Err(RotatedSecretError::NotInHistory);
    }
    if changes.first().map(|change| change.new_public_key) != Some(public_key) {
        return Err(RotatedSecretError::Replaced);
    }
    let mut key = current.clone();
    for _ in 0..installed_by.len() {
        let Some(encrypted) = installed_by.get(&key.verifying_key().to_bytes()) else {
            break;
        };
        key = decrypt_old_private_key(encrypted, &key);
    }
    let (derived, _) = derive_wallet_public_state(&key.verifying_key().to_bytes(), network)
        .map_err(|_| RotatedSecretError::Derivation)?;
    if derived != *address {
        return Err(RotatedSecretError::OtherWallet);
    }
    private_key_secret_text(&key, Some(half)).ok_or(RotatedSecretError::Derivation)
}

/// Reports whether the entered words are a private-key secret.
///
/// That is one Ed25519 private key, optionally followed by the 12-word signing
/// half that a key rotation of its wallet generated. Pass the words exactly as
/// an `ImportWalletRequest` would carry them; a key may also arrive as one
/// element together with its words. Wallet import accepts every secret this
/// function reports.
///
/// The key is 64 hex digits (the Ed25519 seed), 128 hex digits (the seed
/// followed by its public key), either with an optional `0x` prefix, or
/// standard or URL-safe base64 of 32 or 64 bytes. The function logs nothing.
#[uniffi::export]
#[must_use]
pub fn detect_private_key(words: Vec<String>) -> bool {
    let words = Zeroizing::new(words);
    let phrase = Zeroizing::new(words.join(" "));
    matches!(
        WalletSecret::parse(&phrase),
        Ok(WalletSecret::PrivateKey(_))
    )
}

/// Returns the 32-byte anchor public key of a private-key secret.
///
/// The anchor key is the private key's own public key; it determines the
/// wallet address on every network and does not change on key rotation. No
/// storage or network is used.
#[uniffi::export]
pub fn private_key_public_key(phrase: String) -> Result<Vec<u8>, WalletLifecycleError> {
    let phrase = Zeroizing::new(phrase);
    match WalletSecret::parse(&phrase) {
        Ok(WalletSecret::PrivateKey(secret)) => {
            Ok(secret.anchor.verifying_key().to_bytes().to_vec())
        }
        Ok(WalletSecret::Rotation(_)) | Err(_) => Err(WalletLifecycleError::InvalidRecoveryPhrase),
    }
}

/// Decodes one private-key token into its Ed25519 seed.
fn decode_private_key(token: &str) -> Option<Zeroizing<[u8; SEED_LEN]>> {
    let bytes = decode_hex(token).or_else(|| decode_base64(token))?;
    match bytes.len() {
        SEED_LEN => seed_from(&bytes),
        KEY_PAIR_LEN => {
            let (seed, public_key) = bytes.split_at_checked(SEED_LEN)?;
            let seed = seed_from(seed)?;
            let derived = SigningKey::from_bytes(&seed).verifying_key().to_bytes();
            (derived.as_slice() == public_key).then_some(seed)
        }
        _ => None,
    }
}

fn seed_from(bytes: &[u8]) -> Option<Zeroizing<[u8; SEED_LEN]>> {
    let mut seed = Zeroizing::new([0_u8; SEED_LEN]);
    seed.as_mut_slice().copy_from_slice(
        bytes
            .get(..SEED_LEN)
            .filter(|head| head.len() == bytes.len())?,
    );
    Some(seed)
}

fn decode_hex(token: &str) -> Option<Zeroizing<Vec<u8>>> {
    let digits = token
        .strip_prefix("0x")
        .or_else(|| token.strip_prefix("0X"))
        .unwrap_or(token);
    if !matches!(digits.len(), 64 | 128) || !digits.bytes().all(|byte| byte.is_ascii_hexdigit()) {
        return None;
    }
    let mut bytes = Zeroizing::new(Vec::with_capacity(KEY_PAIR_LEN));
    for pair in digits.as_bytes().chunks_exact(2) {
        let pair = std::str::from_utf8(pair).ok()?;
        bytes.push(u8::from_str_radix(pair, 16).ok()?);
    }
    Some(bytes)
}

/// Room for the decode estimate of the longest accepted base64 token, 88 characters.
const BASE64_BUFFER_LEN: usize = 96;

/// Decodes base64 in place, so failed attempts never leave key bytes on the heap.
fn decode_base64(token: &str) -> Option<Zeroizing<Vec<u8>>> {
    let mut buffer = Zeroizing::new([0_u8; BASE64_BUFFER_LEN]);
    let len = [STANDARD, STANDARD_NO_PAD, URL_SAFE, URL_SAFE_NO_PAD]
        .iter()
        .find_map(|engine| engine.decode_slice(token, buffer.as_mut_slice()).ok())?;
    buffer
        .get(..len)
        .map(|bytes| Zeroizing::new(bytes.to_vec()))
}

fn push_hex(text: &mut String, bytes: &[u8]) -> fmt::Result {
    for byte in bytes {
        write!(text, "{byte:02x}")?;
    }
    Ok(())
}
