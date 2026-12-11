# D0A disposable interoperability experiment

Run `python tools/direct-distribution-d0a/check.py` from repository root with JDK 21 and Python cryptography installed. Generates only ephemeral test keys. No production trust anchors, Android package, network, license issuer tool or persistent private key. Java command accepts caller-supplied test public keys; that is NOT a production trust policy. All D0A tokens invalid in future production format. Test is desktop JVM, not Android Keystore. See docs/DIRECT_DISTRIBUTION_D0_AUDIT.md for evidence and pending checks.
