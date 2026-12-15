import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';

/// Where the JWT lives between app launches.
///
/// «Запомнить меня» → the token goes to the OS keystore (Keychain / Android
/// Keystore) and survives a restart; otherwise it is kept in memory only.
abstract interface class TokenStorage {
  /// Token for the current session, or null when the user is signed out.
  Future<String?> read();

  Future<void> save(String token, {bool persist = true});

  Future<void> clear();
}

/// Production storage: encrypted platform storage plus an in-memory copy,
/// so the interceptor does not hit the keystore on every request.
class SecureTokenStorage implements TokenStorage {
  SecureTokenStorage([FlutterSecureStorage? storage])
    : _storage = storage ?? const FlutterSecureStorage();

  static const String _key = 'flow.token';

  final FlutterSecureStorage _storage;
  String? _memory;
  bool _loaded = false;

  @override
  Future<String?> read() async {
    if (!_loaded) {
      _memory = await _storage.read(key: _key);
      _loaded = true;
    }
    return _memory;
  }

  @override
  Future<void> save(String token, {bool persist = true}) async {
    _memory = token;
    _loaded = true;
    if (persist) {
      await _storage.write(key: _key, value: token);
    } else {
      await _storage.delete(key: _key);
    }
  }

  @override
  Future<void> clear() async {
    _memory = null;
    _loaded = true;
    await _storage.delete(key: _key);
  }
}

/// Storage for tests: no platform channels involved.
class InMemoryTokenStorage implements TokenStorage {
  InMemoryTokenStorage([this.token]);

  String? token;

  @override
  Future<String?> read() async => token;

  @override
  Future<void> save(String token, {bool persist = true}) async =>
      this.token = token;

  @override
  Future<void> clear() async => token = null;
}

final tokenStorageProvider = Provider<TokenStorage>(
  (ref) => SecureTokenStorage(),
);
