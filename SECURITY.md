# Security

## Reporting a vulnerability

Please don't open a public issue for a security problem. Report it privately through GitHub's [private vulnerability reporting](https://github.com/alejandrosanchezcabana/ControlCenter/security/advisories/new) instead. Include what you found, how to reproduce it, and which version or commit you tested.

You'll get an answer as soon as the maintainer can look at it. Once there's a fix, the advisory is published with credit to you, unless you'd rather stay anonymous.

## Supported versions

Only the latest `main` is supported. There are no release branches.

## Scope

ControlCenter is a launcher. It reads your app list and, with your permission, notifications and location, and it fetches weather and news over the network. Issues that matter most:

- Data leaving the device beyond what the [README](README.md#permissions-and-privacy) describes.
- Another app being able to use ControlCenter's permissions or exported components.
- Feed or weather responses that can crash the launcher or run code.
