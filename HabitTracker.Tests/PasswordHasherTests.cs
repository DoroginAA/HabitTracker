using HabitTracker.Helpers;
using Microsoft.VisualStudio.TestTools.UnitTesting;

namespace HabitTracker.Tests
{
    /// <summary>
    /// Тесты хеширования паролей (SHA256).
    /// </summary>
    [TestClass]
    public class PasswordHasherTests
    {
        [TestMethod]
        public void Hash_SamePassword_ProducesSameHash()
        {
            // Хеширование детерминировано: один пароль → один хеш
            var hash1 = PasswordHasher.Hash("secret123");
            var hash2 = PasswordHasher.Hash("secret123");
            Assert.AreEqual(hash1, hash2);
        }

        [TestMethod]
        public void Hash_DifferentPasswords_ProducesDifferentHashes()
        {
            var hash1 = PasswordHasher.Hash("password1");
            var hash2 = PasswordHasher.Hash("password2");
            Assert.AreNotEqual(hash1, hash2);
        }

        [TestMethod]
        public void Hash_KnownVector_MatchesSha256()
        {
            // Контрольная строка: SHA256 от «password» должен совпадать с известным значением
            var hash = PasswordHasher.Hash("password");
            Assert.AreEqual("5e884898da28047151d0e56f8dc6292773603d0d6aabbdd62a11ef721d1542d8", hash);
        }

        [TestMethod]
        public void Hash_EmptyPassword_IsNotEmpty()
        {
            // Пустой пароль всё равно хешируется (это не наша задача — валидировать его)
            var hash = PasswordHasher.Hash("");
            Assert.IsFalse(string.IsNullOrEmpty(hash));
        }
    }
}